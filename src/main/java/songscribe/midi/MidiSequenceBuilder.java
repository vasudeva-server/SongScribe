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
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.PlayOrder;
import songscribe.dom.Song;
import songscribe.dom.TempoMap;

/**
 * Builds the MIDI sequence that plays a song: whole, from a given note to its end, or from a given
 * note and then whole.
 */
public final class MidiSequenceBuilder {

    private static final int PERCENT = 100;

    /**
     * How the sound of a struck note ends, in ticks from the start of the element that releases it.
     *
     * @param closingSlide {@code null} when the note holds its pitch to the release
     */
    private record Release(int releaseTicks, @Nullable ClosingSlide closingSlide) {

        /** The slide loses the time before {@code earliestTicks}, and is dropped when none is left. */
        Release withSlideNoEarlierThan(int earliestTicks) {
            if (closingSlide == null || closingSlide.startTicks() >= earliestTicks) {
                return this;
            }

            var lengthTicks = closingSlide.endTicks() - earliestTicks;
            var shortened = lengthTicks > 0
                ? new ClosingSlide(earliestTicks, lengthTicks, closingSlide.shape())
                : null;

            return new Release(releaseTicks, shortened);
        }
    }

    private record ClosingSlide(int startTicks, int lengthTicks, SlideShape shape) {

        static ClosingSlide endingAt(int endTicks, SlideShape shape) {
            var lengthTicks = SlideShape.closingSlideTicks(endTicks);

            return new ClosingSlide(endTicks - lengthTicks, lengthTicks, shape);
        }

        int endTicks() {
            return startTicks + lengthTicks;
        }
    }

    private final Song song;
    private final PlaybackSettings settings;
    private final TempoMap tempoMap;
    private final VelocityMap velocityMap;
    private final PlaybackTrack track;

    private Tick now = Tick.START;

    /** The pitch of a grace note that the next note to strike slides in from. */
    private @Nullable Integer waitingGracePitch = null;

    /** The pitch that sounds on because its note is tied to the next one. */
    private @Nullable Integer tiedPitch = null;

    private MidiSequenceBuilder(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
        this.song = song;
        this.settings = settings;
        tempoMap = TempoMap.from(song);
        velocityMap = VelocityMap.from(song);
        track = new PlaybackTrack(settings.instrument());
    }

    /**
     * The elements play in the order that {@link PlayOrder#from} gives for
     * {@link PlaybackSettings#repeats()}, on the General MIDI instrument
     * {@link PlaybackSettings#instrument()}.
     *
     * <p>Each note and rest takes the time that {@link Line#performedTicksAt} gives it, and no
     * other element takes time.
     *
     * <p>A note strikes where it starts, as hard as {@link VelocityMap} states for its location.
     * It releases after the share of its time that {@link PlaybackSettings#noteDuration()} gives,
     * or its {@linkplain NoteElement#findMidiDurationOverride own override}, rounded down to a
     * whole tick. A note whose glissando has a {@linkplain Line#glissandoTargetAt target} instead
     * releases one tick before the end of its time, whatever its articulation, so that the reset
     * of the pitch bend at the next strike is not heard on it, and slides to the pitch of the
     * target. A note with a fall keeps its articulation and slides down to its release.
     *
     * <p>A tie chain sounds as one note: its first note strikes, the notes tied into it strike
     * nothing, and it releases where its last note does. Where playback does not go from a tied
     * note to the note that its tie leads to, as at a repeat or a skipped ending, the pitch
     * releases at the end of the time of the tied note. A note that playback reaches without the
     * note tied to it strikes.
     *
     * <p>A grace note with a glissando strikes nothing. The note that it leads to starts at the
     * pitch of the grace note, slides to its own, and strikes softer. That slide is as long as it
     * is on a note with no glissando or fall of its own. The note's own glissando or fall starts
     * no earlier than the end of that slide, and does not sound when no time is left for it.
     *
     * <p>Each element plays at the speed in force at its location in the score, scaled by
     * {@link PlaybackSettings#playbackTempo()}, also where a repeat or a skipped ending leads to
     * it.
     *
     * @param start an element of {@code song}, or {@link ElementLocation#SONG_START}
     * @invariant for each step of the order, the sequence holds the {@link ReachedElementMarker} of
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

    /**
     * @param repeatTick where the whole song begins in {@code sequence}
     */
    public record LeadInSequence(Sequence sequence, long repeatTick) {
    }

    /**
     * The song from {@code leadInStart} to its end, then the whole song, each as {@link #build}
     * plays it. A player that loops from {@link LeadInSequence#repeatTick} hears the part before it
     * once.
     *
     * @param leadInStart as the {@code start} of {@link #build}
     */
    public static LeadInSequence buildWithLeadIn(Song song, PlaybackSettings settings, ElementLocation leadInStart)
        throws InvalidMidiDataException {
        var builder = new MidiSequenceBuilder(song, settings);
        builder.playFrom(leadInStart);
        var repeatTick = builder.now.value();
        builder.playFrom(ElementLocation.SONG_START);

        return new LeadInSequence(builder.track.end(builder.now), repeatTick);
    }

    private Sequence buildFrom(ElementLocation start) throws InvalidMidiDataException {
        playFrom(start);

        return track.end(now);
    }

    private void playFrom(ElementLocation start) throws InvalidMidiDataException {
        for (var step : PlayOrder.from(song, start, settings.repeats()).steps()) {
            play(step);
        }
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

        if (step.startsPassage() || elementIndex == 0) {
            waitingGracePitch = null;
        }

        if (step.startsPassage() || tempoMap.speedChangesAt(location)) {
            track.setTempo(now, tempoMap.quarterNotesPerMinuteAt(location), settings.playbackTempo());
        }

        track.mark(now, location);

        if (element instanceof NoteElement graceNote && element.getType().isGraceNote()) {
            waitingGracePitch = graceNote.getPitch();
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
        // A note that a tie leads into still strikes when playback did not sound the note tied to
        // it, so this asks what sounds and not what the score ties.
        var graceSlideTicks = tiedPitch == null ? strike(location, note, noteTicks) : 0;

        if (note.tie() == null) {
            release(note, releaseOf(location, note, noteTicks).withSlideNoEarlierThan(graceSlideTicks));
            tiedPitch = null;
        } else {
            tiedPitch = note.getPitch();
        }
    }

    /**
     * @return the length of the slide in from the waiting grace note, 0 when none waits
     */
    private int strike(ElementLocation location, NoteElement note, int noteTicks)
        throws InvalidMidiDataException {
        var pitch = note.getPitch();
        var velocity = velocityMap.velocityAt(location);
        var graceSlideTicks = 0;

        if (waitingGracePitch != null) {
            graceSlideTicks = SlideShape.graceSlideTicks(noteTicks);
            track.slide(now, graceSlideTicks, SlideShape.fromGraceNote(waitingGracePitch - pitch));
            velocity = velocity.afterGraceNote();
            waitingGracePitch = null;
        }

        track.strike(now, pitch, velocity);

        return graceSlideTicks;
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
