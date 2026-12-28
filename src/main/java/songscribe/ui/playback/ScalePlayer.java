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

package songscribe.ui.playback;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;

import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.NoteValue;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.midi.PlaybackTempo;
import songscribe.midi.PlaybackTrack;
import songscribe.midi.Tick;
import songscribe.midi.Velocity;

/**
 * Plays the scale that lets the user hear an instrument, over and over until it is stopped.
 *
 * <p>Use it on the EDT only.
 */
public final class ScalePlayer {

    /** The MIDI pitch of the first note of the scale, D♭4. */
    public static final int FIRST_PITCH = 61;

    // Db major scale: Db4, Eb4, F4, Gb4, Ab4, Bb4, C5, Db5
    private static final int[] SCALE = {FIRST_PITCH, 63, 65, 66, 68, 70, 72, 73};

    private static final Velocity SCALE_VELOCITY = new Velocity(70);
    private static final int SCALE_BEATS_PER_MINUTE = 120;
    private static final QuarterNotesPerMinute SCALE_TEMPO =
        QuarterNotesPerMinute.of(new BeatsPerMinute(SCALE_BEATS_PER_MINUTE), BeatUnit.CROTCHET);

    private static final ValueProperty<Boolean> PLAYING = new ValueProperty<>(false);

    private static SequencePlayer.@Nullable Run scaleRun = null;

    private static final SequencePlayer.Use SCALE_USE = () -> {
        scaleRun = null;
        PLAYING.set(false);
    };

    private ScalePlayer() {
    }

    /** Whether the scale plays, however it started or stopped. */
    public static ObservableValue<Boolean> playing() {
        return PLAYING;
    }

    /**
     * Starts at the first note, also when the scale already plays, on the instrument that is chosen
     * at that moment; a later choice is heard only after another start. A scale that the sequencer
     * refuses does not play.
     */
    public static void start(SequencePlayer player) throws InvalidMidiDataException {
        // Stored after the start, because the start ends an earlier scale, which clears the field.
        scaleRun = player.start(SCALE_USE, new SequencePlayer.Script.Endless(buildSequence(), 0));
        PLAYING.set(true);
    }

    public static void stop() {
        var run = scaleRun;

        if (run != null) {
            run.stop();
        }
    }

    private static Sequence buildSequence() throws InvalidMidiDataException {
        var track = new PlaybackTrack(MidiController.chosenProgram());
        track.setTempo(Tick.START, SCALE_TEMPO, PlaybackTempo.PERCENT_100);

        var tick = Tick.START;

        for (var pitch : SCALE) {
            track.strike(tick, pitch, SCALE_VELOCITY);
            tick = tick.plus(NoteValue.EIGHTH.ticks());
            track.release(tick, pitch);
        }

        return track.end(tick);
    }
}
