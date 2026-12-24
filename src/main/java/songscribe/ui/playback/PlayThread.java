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

import org.jspecify.annotations.Nullable;

import songscribe.midi.MidiProgram;

/**
 * Sounds one note of the chosen instrument for a moment, apart from any playback. Make it on the EDT,
 * because it reads the chosen instrument.
 */
public class PlayThread implements Runnable {

    private static final int NOTE_DURATION_MS = 700;

    private final int pitch;
    private final boolean playNoteOn;

    // Read here and not in run(), because the preferences are not safe to read off the EDT.
    private final MidiProgram instrument = MidiProgram.chosen();

    private @Nullable Thread thread;

    public PlayThread(int pitch) {
        this(pitch, true);
    }

    public PlayThread(int pitch, boolean playNoteOn) {
        this.pitch = pitch;
        this.playNoteOn = playNoteOn;
    }

    public void start() {
        thread = new Thread(this);
        thread.start();
    }

    public void join(long millis) throws InterruptedException {
        if (thread != null) {
            thread.join(millis);
        }
    }

    public boolean isAlive() {
        return thread != null && thread.isAlive();
    }

    @Override
    public void run() {
        if (playNoteOn) {
            sendNoteOn(pitch, instrument);
        }

        try {
            Thread.sleep(NOTE_DURATION_MS);
        } catch (InterruptedException ignored) {
        }

        sendNoteOff(pitch);
    }

    private static void setupInstrument(MidiProgram instrument) throws InvalidMidiDataException {
        var receiver = MidiController.midiReceiver;

        if (receiver == null) {
            return;
        }

        var bankMsb = new ShortMessage();
        bankMsb.setMessage(ShortMessage.CONTROL_CHANGE, 0, 0, 0);
        receiver.send(bankMsb, MidiController.NO_TIMESTAMP);

        var bankLsb = new ShortMessage();
        bankLsb.setMessage(ShortMessage.CONTROL_CHANGE, 0, 32, 0);
        receiver.send(bankLsb, MidiController.NO_TIMESTAMP);

        var programChange = new ShortMessage();
        programChange.setMessage(ShortMessage.PROGRAM_CHANGE, 0, instrument.number(), 0);
        receiver.send(programChange, MidiController.NO_TIMESTAMP);
    }

    /** Call it on the EDT, because it reads the chosen instrument. */
    public static void sendNoteOn(int pitch) {
        sendNoteOn(pitch, MidiProgram.chosen());
    }

    private static void sendNoteOn(int pitch, MidiProgram instrument) {
        if (MidiController.midiReceiver == null) {
            return;
        }

        try {
            setupInstrument(instrument);
            var on = new ShortMessage();
            on.setMessage(ShortMessage.NOTE_ON, 0, pitch, PlaybackController.SELECTED_NOTE_VELOCITY);
            MidiController.midiReceiver.send(on, MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException ignored) {
        }
    }

    public static void sendNoteOff(int pitch) {
        if (MidiController.midiReceiver == null) {
            return;
        }

        try {
            var off = new ShortMessage();
            off.setMessage(ShortMessage.NOTE_OFF, 0, pitch, 0);
            MidiController.midiReceiver.send(off, MidiController.NO_TIMESTAMP);
        } catch (InvalidMidiDataException ignored) {
        }
    }
}
