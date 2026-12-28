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

import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.ShortMessage;

/**
 * An instrument, as the number that selects it in the General MIDI bank.
 *
 * @param number 0 to {@value #MAX_NUMBER}
 */
public record MidiProgram(int number) {

    public static final int MAX_NUMBER = 127;

    public static final int GENERAL_MIDI_BANK = 0;

    public MidiProgram {
        if (!isValid(number)) {
            throw new IllegalArgumentException("No MIDI program has the number " + number);
        }
    }

    /**
     * The messages that select this instrument on the {@link PlaybackChannel}. Send all of them, in
     * this order: a program change selects from the bank that was last selected, which can be a bank
     * of variations.
     */
    public List<ShortMessage> selectionMessages() {
        try {
            return List.of(
                PlaybackChannel.controlChange(ControlChange.BANK_SELECT_MSB, GENERAL_MIDI_BANK),
                PlaybackChannel.controlChange(ControlChange.BANK_SELECT_LSB, GENERAL_MIDI_BANK),
                new ShortMessage(ShortMessage.PROGRAM_CHANGE, PlaybackChannel.NUMBER, number, 0));
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot build the messages that select program " + number, e);
        }
    }

    public static boolean isValid(int number) {
        return number >= 0 && number <= MAX_NUMBER;
    }
}
