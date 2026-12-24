/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.midi;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.PlayOrder;
import songscribe.dom.Song;
import songscribe.dom.TempoMap;

/**
 * Builds the MIDI sequence that plays a song, whole or from a given note to its end.
 */
public final class MidiSequenceBuilder {

    private static final int PERCENT = 100;

    /** A grace note that waits for the next note that strikes. */
    private record WaitingGraceNote(int lineIndex, int pitch) {}

    /**
     * How the sound of a struck note ends, in ticks from the start of the element that releases it.
     *
     * @param closingSlide {@code null} when the note holds its pitch to the release
     */
    private record Release(int releaseTicks, @Nullable ClosingSlide closingSlide) {}

    private record ClosingSlide(int startTicks, int lengthTicks, SlideShape shape) {

        static ClosingSlide endingAt(int endTicks, SlideShape shape) {
            var lengthTicks = SlideShape.closingSlideTicks(endTicks);

            return new ClosingSlide(endTicks - lengthTicks, lengthTicks, shape);
        }
    }

    private final Song song;
    private final PlaybackSettings settings;
    private final TempoMap tempoMap;
    private final VelocityMap velocityMap;
    private final PlaybackTrack track = new PlaybackTrack();

    private Tick now = Tick.START;
    private @Nullable WaitingGraceNote waitingGraceNote = null;

    /** The pitch that sounds on because its note is tied to the next one. */
    private @Nullable Integer tiedPitch = null;

    private MidiSequenceBuilder(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
        this.song = song;
        this.settings = settings;
        tempoMap = TempoMap.from(song);
        velocityMap = VelocityMap.from(song);
    }

    /**
     * The sequence that plays {@code song} from {@code start} to its end. The elements play in the
     * order that {@link PlayOrder#from} gives for {@link PlaybackSettings#repeats()}, on the
     * General MIDI instrument {@link PlaybackSettings#instrument()}.
     *
     * <p>Each note and rest takes the time that {@link Line#performedTicksAt} gives it, and no
     * other element takes time.
     *
     * <p>A note strikes where it starts, as hard as {@link VelocityMap} states for its location.
     * It releases after the share of its time that {@link PlaybackSettings#noteDuration()} gives,
     * or its {@linkplain NoteElement#findMidiDurationOverride own override}. A note whose
     * glissando has a {@linkplain Line#glissandoTargetAt target} instead sounds for the whole of
     * its time, whatever its articulation, and slides to the pitch of the target. A note with a
     * fall keeps its articulation and slides down to its release.
     *
     * <p>A tie chain sounds as one note: its first note strikes, the notes tied into it strike
     * nothing, and it releases where its last note does. Where playback does not go from a tied
     * note to the note that its tie leads to, as at a repeat or a skipped ending, the pitch
     * releases at the end of the time of the tied note. A note that playback reaches without the
     * note tied to it strikes.
     *
     * <p>A grace note with a glissando strikes nothing. The note that it leads to starts at the
     * pitch of the grace note, slides to its own, and strikes softer. That slide ends no later
     * than the start of the slide that ends the note.
     *
     * <p>Each element plays at the speed in force at its location in the score, scaled by
     * {@link PlaybackSettings#playbackTempo()}, also where a repeat or a skipped ending leads to
     * it.
     *
     * @param start an element of {@code song}, or {@link ElementLocation#SONG_START}
     * @invariant for each step of the order, the sequence holds the {@link PlayingNoteMarker} of
     *     its element at the tick where playback reaches it, in the order of the steps
     * @invariant the tick at which an element starts depends on {@code song}, {@code start} and
     *     the repeats only, so a tick position keeps its place when another setting changes
     * @invariant the sequence ends where the time of the last note or rest ends, not where its
     *     sound releases, because the end of the sequence is what stops playback
     */
    public static Sequence build(Song song, PlaybackSettings settings, ElementLocation start)
        throws InvalidMidiDataException {
        return new MidiSequenceBuilder(song, settings).buildFrom(start);
    }

    private Sequence buildFrom(ElementLocation start) throws InvalidMidiDataException {
        track.selectMelodicBank();
        track.selectInstrument(settings.instrument());

        for (var step : PlayOrder.from(song, start, settings.repeats()).steps()) {
            play(step);
        }

        return track.end(now);
    }

    private void play(PlayOrder.Step step) throws InvalidMidiDataException {
        var location = step.location();
        var elementIndex = location.elementIndex();
        var line = song.getLine(location.lineIndex());
        var element = line.getElement(elementIndex);

        // The note that a tie leads to does not sound next, so nothing else releases the pitch.
        if (step.startsPassage() && tiedPitch != null) {
            track.release(now, tiedPitch);
            tiedPitch = null;
        }

        // A mid-line key change is never the first element of its line.
        if (elementIndex == 0) {
            var lineKey = line.getKey();

            if (lineKey != null) {
                track.setKey(now, lineKey);
            }
        } else if (element instanceof KeyChangeElement keyChange) {
            track.setKey(now, keyChange.getKey());
        }

        if (step.startsPassage() || tempoMap.speedChangesAt(location)) {
            track.setTempo(now, tempoMap.quarterNotesPerMinuteAt(location), settings.playbackTempo());
        }

        track.mark(now, new PlayingNoteMarker(location.lineIndex(), elementIndex));

        if (element instanceof NoteElement graceNote && element.getType().isGraceNote()) {
            waitingGraceNote = new WaitingGraceNote(location.lineIndex(), graceNote.getPitch());
        } else if (element.getType().isDuration()) {
            var elementTicks = line.performedTicksAt(elementIndex);

            if (element instanceof NoteElement note) {
                playNote(location, note, elementTicks);
            }

            now = now.plus(elementTicks);
        }
    }

    private void playNote(ElementLocation location, NoteElement note, int noteTicks)
        throws InvalidMidiDataException {
        var release = note.tie() == null ? releaseOf(location, note, noteTicks) : null;

        // A note that a tie leads into still strikes when playback did not sound the note tied to
        // it, so this asks what sounds and not what the score ties.
        if (tiedPitch == null) {
            // A slide from a grace note can outlast a short articulation, but it never runs into
            // the slide that ends the note.
            var closingSlide = release == null ? null : release.closingSlide();
            strike(location, note, closingSlide == null ? noteTicks : closingSlide.startTicks());
        }

        if (release == null) {
            tiedPitch = note.getPitch();
        } else {
            release(note, release);
            tiedPitch = null;
        }
    }

    private void strike(ElementLocation location, NoteElement note, int graceSlideRoom)
        throws InvalidMidiDataException {
        var pitch = note.getPitch();
        var velocity = velocityMap.velocityAt(location);
        var graceNote = takeWaitingGraceNote(location.lineIndex());

        if (graceNote != null) {
            track.slide(
                now,
                SlideShape.graceSlideTicks(graceSlideRoom),
                SlideShape.fromGraceNote(graceNote.pitch() - pitch));
            velocity = velocity.afterGraceNote();
        }

        track.strike(now, pitch, velocity);
    }

    private @Nullable WaitingGraceNote takeWaitingGraceNote(int lineIndex) {
        var graceNote = waitingGraceNote;
        waitingGraceNote = null;

        if (graceNote == null) {
            return null;
        }

        // How a grace note sounds that waits past the end of its line is not decided: see GitHub
        // issue #877.
        return switch (settings.repeats()) {
            case TAKEN -> graceNote;
            case NOT_TAKEN -> graceNote.lineIndex() == lineIndex ? graceNote : null;
        };
    }

    private Release releaseOf(ElementLocation location, NoteElement note, int noteTicks) {
        var articulatedTicks = articulatedTicks(note, noteTicks);

        return switch (note.getSlide()) {
            case null -> new Release(articulatedTicks, null);
            case FALL -> new Release(articulatedTicks, ClosingSlide.endingAt(articulatedTicks, SlideShape.FALL));
            case GLISSANDO -> {
                var target = song.getLine(location.lineIndex()).glissandoTargetAt(location.elementIndex());

                if (target == null) {
                    yield new Release(articulatedTicks, null);
                }

                var glissando = SlideShape.glissando(target.getPitch() - note.getPitch());

                // The next note strikes on the tick where the glissando ends, and the strike sets the
                // bend back to the center. The earlier release keeps this note from sounding at that
                // pitch.
                yield new Release(noteTicks - 1, ClosingSlide.endingAt(noteTicks, glissando));
            }
        };
    }

    private void release(NoteElement note, Release release) throws InvalidMidiDataException {
        var slide = release.closingSlide();

        if (slide != null) {
            track.slide(now.plus(slide.startTicks()), slide.lengthTicks(), slide.shape());
        }

        track.release(now.plus(release.releaseTicks()), note.getPitch());
    }

    private int articulatedTicks(NoteElement note, int noteTicks) {
        var override = note.findMidiDurationOverride();
        var percent = override == null ? settings.noteDuration().percent() : override;

        return (int) (noteTicks * (long) percent / PERCENT);
    }
}
