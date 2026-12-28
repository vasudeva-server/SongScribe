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
import javax.sound.midi.ShortMessage;

/** The one MIDI channel on which every note of the application sounds. */
public final class PlaybackChannel {

    public static final int NUMBER = 0;

    /**
     * The {@link ControlChange#EXPRESSION} of every note, except during a slide that changes the
     * loudness. A second value makes notes under one dynamic differ in loudness.
     */
    public static final int NORMAL_EXPRESSION = 110;

    public static final int PITCH_BEND_CENTER = 8192;
    public static final int PITCH_BEND_MAX = 16383;

    private static final int DATA_BITS = 7;
    private static final int DATA_MASK = 0x7F;

    private PlaybackChannel() {}

    /**
     * @param value 0 to {@value ControlChange#MAX_VALUE}
     */
    public static ShortMessage controlChange(ControlChange controller, int value)
        throws InvalidMidiDataException {
        return new ShortMessage(ShortMessage.CONTROL_CHANGE, NUMBER, controller.number(), value);
    }

    public static ShortMessage noteOn(int pitch, Velocity velocity) throws InvalidMidiDataException {
        return new ShortMessage(ShortMessage.NOTE_ON, NUMBER, pitch, velocity.value());
    }

    public static ShortMessage noteOff(int pitch) throws InvalidMidiDataException {
        return new ShortMessage(ShortMessage.NOTE_OFF, NUMBER, pitch, 0);
    }

    /**
     * @param value 0 to {@value #PITCH_BEND_MAX}, where {@value #PITCH_BEND_CENTER} is no bend
     */
    public static ShortMessage pitchBend(int value) throws InvalidMidiDataException {
        return new ShortMessage(ShortMessage.PITCH_BEND, NUMBER, value & DATA_MASK, value >> DATA_BITS);
    }
}
