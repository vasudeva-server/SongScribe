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
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.SysexMessage;

import songscribe.midi.ControlChange;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackChannel;

/**
 * Sends messages to the synthesizer, apart from what its sequencer plays. Once the devices are open,
 * use it on the EDT only.
 */
public final class MidiOutput {

    private static final long NO_TIMESTAMP = -1;

    private static final int CENTER_PAN = 64;
    private static final int DEFAULT_REVERB_SEND = 35;
    private static final int DEFAULT_CHORUS_SEND = 10;

    // General MIDI System On, a universal non-real-time SysEx message from the MIDI 1.0 specification.
    private static final byte[] GENERAL_MIDI_SYSTEM_ON =
            {(byte) 0xF0, 0x7E, 0x7F, 0x09, 0x01, (byte) 0xF7};

    private final Receiver receiver;

    MidiOutput(Receiver receiver) {
        this.receiver = receiver;
    }

    void send(MidiMessage message) {
        receiver.send(message, NO_TIMESTAMP);
    }

    /**
     * Call this before each playback, because the sequencer resets all controllers each time it
     * stops. It cuts off every note that sounds, and puts the {@link PlaybackChannel} back to its
     * start values, the instrument included, with {@code volume} as its volume. Select the instrument
     * after it, or play a sequence that selects one.
     */
    void prepareForPlayback(PlaybackVolume volume) {
        reset();
        setVolume(volume);
    }

    void setVolume(PlaybackVolume volume) {
        try {
            sendControlChange(ControlChange.VOLUME, volume.controllerValue());
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot build the message that sets the volume", e);
        }
    }

    void selectProgram(MidiProgram program) {
        for (var message : program.selectionMessages()) {
            send(message);
        }
    }

    /** Sets no volume, so set one before anything sounds. */
    void reset() {
        try {
            var gmOn = new SysexMessage();
            gmOn.setMessage(GENERAL_MIDI_SYSTEM_ON, GENERAL_MIDI_SYSTEM_ON.length);
            send(gmOn);

            sendControlChange(ControlChange.BANK_SELECT_MSB, MidiProgram.GENERAL_MIDI_BANK);
            sendControlChange(ControlChange.BANK_SELECT_LSB, MidiProgram.GENERAL_MIDI_BANK);
            sendControlChange(ControlChange.PAN, CENTER_PAN);
            sendControlChange(ControlChange.EXPRESSION, PlaybackChannel.NORMAL_EXPRESSION);
            sendControlChange(ControlChange.REVERB_SEND, DEFAULT_REVERB_SEND);
            sendControlChange(ControlChange.CHORUS_SEND, DEFAULT_CHORUS_SEND);
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot build the messages that reset the channel", e);
        }
    }

    private void sendControlChange(ControlChange controller, int value) throws InvalidMidiDataException {
        send(PlaybackChannel.controlChange(controller, value));
    }
}
