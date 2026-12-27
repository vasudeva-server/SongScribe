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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.midi.ControlChange;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackChannel;

/**
 * Sounds one note for a moment, apart from any playback.
 */
public class NotePreview {

    private static final Logger LOG = LoggerFactory.getLogger(NotePreview.class);

    private static final int NOTE_DURATION_MS = 700;
    private static final int NOTE_VELOCITY = 100;

    // Matches the "Soft" stop on the Prefs volume slider.
    private static final double SELECTED_NOTE_VOLUME_FRACTION = 0.75;
    private static final int SELECTED_NOTE_VELOCITY =
        (int) Math.round(NOTE_VELOCITY * SELECTED_NOTE_VOLUME_FRACTION);

    private final int pitch;
    private final MidiProgram instrument;

    /** Call it on the EDT. */
    public NotePreview(int pitch) {
        this.pitch = pitch;
        this.instrument = MidiController.chosenProgram();
    }

    public void start() {
        new Thread(this::sound).start();
    }

    private void sound() {
        sendNoteOn();

        try {
            Thread.sleep(NOTE_DURATION_MS);
        } catch (InterruptedException ignored) {
        }

        sendNoteOff();
    }

    private void sendNoteOn() {
        var receiver = MidiController.midiReceiver;

        if (receiver == null) {
            return;
        }

        try {
            MidiController.selectInstrument(receiver, instrument);

            // The Java sequencer resets all controllers each time it stops, which sets the
            // expression to its maximum.
            receiver.send(
                PlaybackChannel.controlChange(ControlChange.EXPRESSION, PlaybackChannel.NORMAL_EXPRESSION),
                MidiController.NO_TIMESTAMP);

            receiver.send(
                new ShortMessage(ShortMessage.NOTE_ON, PlaybackChannel.NUMBER, pitch, SELECTED_NOTE_VELOCITY),
                MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to start the preview of pitch {}", pitch, e);
        }
    }

    private void sendNoteOff() {
        var receiver = MidiController.midiReceiver;

        if (receiver == null) {
            return;
        }

        try {
            receiver.send(
                new ShortMessage(ShortMessage.NOTE_OFF, PlaybackChannel.NUMBER, pitch, 0),
                MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to stop the preview of pitch {}", pitch, e);
        }
    }
}
