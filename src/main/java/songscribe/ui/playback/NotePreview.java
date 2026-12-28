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
import javax.sound.midi.ShortMessage;
import javax.swing.Timer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.midi.ControlChange;
import songscribe.midi.PlaybackChannel;

/**
 * Sounds one note for a moment, apart from any playback. One preview sounds at a time: a new one
 * ends the earlier one, whatever its pitch. Use it on the EDT only.
 */
public final class NotePreview {

    private static final Logger LOG = LoggerFactory.getLogger(NotePreview.class);

    private static final int NOTE_DURATION_MS = 700;
    private static final int NOTE_VELOCITY = 100;
    private static final double PREVIEW_VOLUME_FRACTION = PlaybackVolume.PERCENT_75.fraction();
    private static final int PREVIEW_VELOCITY = (int) Math.round(NOTE_VELOCITY * PREVIEW_VOLUME_FRACTION);

    private static final Timer END_TIMER = createEndTimer();

    private static @Nullable Integer soundingPitch = null;

    private NotePreview() {
    }

    private static Timer createEndTimer() {
        var timer = new Timer(NOTE_DURATION_MS, _ -> stop());
        timer.setRepeats(false);
        return timer;
    }

    /** Asks no preference. Sound a note that the user selected or inserted through {@link NoteFeedback}. */
    public static void play(int pitch) {
        stop();

        var receiver = MidiController.midiReceiver;

        if (receiver == null) {
            return;
        }

        try {
            MidiController.selectInstrument(receiver, MidiController.chosenProgram());

            // The Java sequencer resets all controllers each time it stops, which sets the
            // expression to its maximum.
            receiver.send(
                PlaybackChannel.controlChange(ControlChange.EXPRESSION, PlaybackChannel.NORMAL_EXPRESSION),
                MidiController.NO_TIMESTAMP);

            receiver.send(
                new ShortMessage(ShortMessage.NOTE_ON, PlaybackChannel.NUMBER, pitch, PREVIEW_VELOCITY),
                MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to start the preview of pitch {}", pitch, e);
            return;
        }

        soundingPitch = pitch;
        END_TIMER.start();
    }

    static void stop() {
        END_TIMER.stop();

        var pitch = soundingPitch;
        var receiver = MidiController.midiReceiver;

        if (pitch == null || receiver == null) {
            return;
        }

        soundingPitch = null;

        try {
            receiver.send(
                new ShortMessage(ShortMessage.NOTE_OFF, PlaybackChannel.NUMBER, pitch, 0),
                MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to stop the preview of pitch {}", pitch, e);
        }
    }
}
