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

import java.math.RoundingMode;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.PlayOrder;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.TempoMap;

/**
 * Builds the MIDI sequence that plays a song, whole or from a given note to its end.
 *
 * <p>A tie chain sounds as one note. Its first note strikes, the notes tied into it strike
 * nothing, and the chain releases once, where its last note releases: at the end of that note's
 * sounding duration, after its articulation and {@link PlaybackSettings#noteDuration()}
 * shorten it. Every note of the chain still advances time by its own written duration.
 *
 * <p>Each element plays at the speed in force at its location in the score, scaled by
 * {@link PlaybackSettings#playbackTempo()}. That holds also for the element that playback lands on after a
 * repeat jumps back or an ending is skipped, whatever speed was in force where playback left off.
 *
 * <p>The sequence ends where the last played element's written duration ends, not where that
 * element's sound releases, because the end of the sequence is what stops playback.
 */
public final class MidiSequenceBuilder {

    private static final double GRACE_HOST_VELOCITY_RATIO = 0.85;

    private static final int PERCENT = 100;

    /** A grace note that waits for the next note that strikes. */
    private record WaitingGraceNote(int lineIndex, int pitch) {}

    /**
     * How the sound of a struck note ends, in ticks from the start of the element that releases it.
     *
     * @param soundingTicks when the note releases
     * @param steadyTicks   when the note leaves its own pitch, or releases
     * @param slide         {@code null} when the note holds its pitch to the release
     */
    private record Release(int soundingTicks, int steadyTicks, @Nullable SlideShape slide) {

        static Release steady(int soundingTicks) {
            return new Release(soundingTicks, soundingTicks, null);
        }

        static Release sliding(int soundingTicks, SlideShape slide) {
            return new Release(
                soundingTicks, soundingTicks - SlideShape.closingSlideTicks(soundingTicks), slide);
        }
    }

    private final Song song;
    private final PlaybackSettings settings;
    private final TempoMap tempoMap;
    private final VelocityMap velocityMap;
    private final PlaybackTrack track = new PlaybackTrack();

    private int ticks = 0;
    private @Nullable WaitingGraceNote waitingGraceNote = null;

    private MidiSequenceBuilder(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
        this.song = song;
        this.settings = settings;
        tempoMap = TempoMap.from(song);
        velocityMap = VelocityMap.build(song, VelocityMap.MAX_VELOCITY);
    }

    public static Sequence buildFullSequence(Song song, PlaybackSettings settings)
        throws InvalidMidiDataException {
        return buildFromNoteToEnd(song, settings, new ElementLocation(0, 0));
    }

    public static Sequence buildFromNoteToEnd(Song song, PlaybackSettings settings, ElementLocation start)
        throws InvalidMidiDataException {
        return new MidiSequenceBuilder(song, settings).build(start);
    }

    private Sequence build(ElementLocation start) throws InvalidMidiDataException {
        track.selectMelodicBank();
        track.selectInstrument(settings.instrument());

        var playOrder = settings.playWithRepeats()
            ? PlayOrder.withRepeats(song, start)
            : PlayOrder.withoutRepeats(song, start);

        for (var step : playOrder.steps()) {
            play(step);
        }

        return track.end(ticks);
    }

    private void play(PlayOrder.Step step) throws InvalidMidiDataException {
        var location = step.location();
        var elementIndex = location.elementIndex();
        var line = song.getLine(location.lineIndex());
        var element = line.getElement(elementIndex);

        // A mid-line key change is never the first element of its line.
        if (elementIndex == 0) {
            var lineKey = line.getKey();

            if (lineKey != null) {
                track.setKey(ticks, lineKey);
            }
        } else if (element instanceof KeyChangeElement keyChange) {
            track.setKey(ticks, keyChange.getKey());
        }

        if (step.startsPassage() || tempoMap.speedChangesAt(location)) {
            track.setTempo(ticks, tempoMap.quarterNotesPerMinuteAt(location), settings.playbackTempo());
        }

        track.mark(ticks, new PlayingNoteMarker(location.lineIndex(), elementIndex));

        if (element instanceof NoteElement graceNote && element.getType().isGraceNote()) {
            waitingGraceNote = new WaitingGraceNote(location.lineIndex(), graceNote.getPitch());
        } else if (element.getType().isDuration()) {
            var elementTicks = elementTicks(line, elementIndex);

            if (element instanceof NoteElement note) {
                playNote(location, note, elementTicks);
            }

            ticks += elementTicks;
        }
    }

    private void playNote(ElementLocation location, NoteElement note, int noteTicks)
        throws InvalidMidiDataException {
        var release = note.tie() == null ? releaseOf(location, note, noteTicks) : null;

        if (note.incomingTie() == null) {
            // A slide from a grace note can outlast a short articulation, but it never runs into
            // the slide that ends the note.
            var graceSlideRoom = release == null || release.slide() == null ? noteTicks : release.steadyTicks();
            strike(location, note, graceSlideRoom);
        }

        if (release != null) {
            release(note, release);
        }
    }

    private void strike(ElementLocation location, NoteElement note, int graceSlideRoom)
        throws InvalidMidiDataException {
        var pitch = note.getPitch();
        var velocity = velocityMap.getVelocity(location.lineIndex(), location.elementIndex());
        var graceNote = takeWaitingGraceNote(location.lineIndex());

        if (graceNote != null) {
            track.slide(
                ticks,
                SlideShape.graceSlideTicks(graceSlideRoom),
                SlideShape.fromGraceNote(graceNote.pitch() - pitch));
            velocity = (int) (velocity * GRACE_HOST_VELOCITY_RATIO);
        }

        track.strike(ticks, pitch, velocity);
    }

    private @Nullable WaitingGraceNote takeWaitingGraceNote(int lineIndex) {
        var graceNote = waitingGraceNote;
        waitingGraceNote = null;

        // How a grace note sounds that waits past the end of its line is not decided: see GitHub
        // issue #877.
        return graceNote != null && (settings.playWithRepeats() || graceNote.lineIndex() == lineIndex)
            ? graceNote
            : null;
    }

    /**
     * A glissando joins its note to the next one, so its note sounds for the whole of
     * {@code noteTicks}, whatever articulation it has. The note of a fall keeps its articulation.
     */
    private Release releaseOf(ElementLocation location, NoteElement note, int noteTicks) {
        var articulatedTicks = articulatedTicks(note, noteTicks);

        return switch (note.getSlide()) {
            case null -> Release.steady(articulatedTicks);
            case FALL -> Release.sliding(articulatedTicks, SlideShape.FALL);
            case GLISSANDO -> {
                var target = glissandoTarget(location);

                yield target == null
                    ? Release.steady(articulatedTicks)
                    : Release.sliding(noteTicks, SlideShape.glissando(target.getPitch() - note.getPitch()));
            }
        };
    }

    private @Nullable NoteElement glissandoTarget(ElementLocation location) {
        var line = song.getLine(location.lineIndex());
        var targetIndex = location.elementIndex() + 1;

        return targetIndex < line.elementCount()
            && line.getElement(targetIndex) instanceof NoteElement target
            && target.getType().isPitchedNote()
            ? target
            : null;
    }

    private void release(NoteElement note, Release release) throws InvalidMidiDataException {
        var soundingTicks = release.soundingTicks();
        var releaseTick = ticks + soundingTicks;
        var slide = release.slide();

        if (slide != null) {
            var steadyTicks = release.steadyTicks();
            track.slide(ticks + steadyTicks, soundingTicks - steadyTicks, slide);

            // The next note strikes on the tick where a glissando ends, and the strike sets the bend
            // back to the center. The earlier release keeps this note from sounding at that pitch.
            if (note.getSlide() == Slide.GLISSANDO) {
                releaseTick--;
            }
        }

        track.release(releaseTick, note.getPitch());
    }

    private int articulatedTicks(NoteElement note, int noteTicks) {
        var override = note.findMidiDurationOverride();
        var percent = override == null ? settings.noteDuration().percent() : override;

        return (int) (noteTicks * (long) percent / PERCENT);
    }

    /**
     * Inside a tuplet the ratio is the one the tuplet stores, never one inferred from the
     * surrounding beat, so what is printed is what is heard.
     */
    private static int elementTicks(Line line, int elementIndex) {
        var writtenTicks = line.getElement(elementIndex).playedDuration();
        var tuplet = line.spanRegistry().findTupletAt(elementIndex);

        if (tuplet == null) {
            return writtenTicks;
        }

        var writtenTicksBefore = 0L;

        for (var i = tuplet.requireAnchorElementIndex(); i < elementIndex; i++) {
            writtenTicksBefore += line.getElement(i).playedDuration();
        }

        var startOffset = tuplet.performedTicks(writtenTicksBefore, RoundingMode.HALF_UP);
        var endOffset = tuplet.performedTicks(writtenTicksBefore + writtenTicks, RoundingMode.HALF_UP);

        return (int) (endOffset - startOffset);
    }
}
