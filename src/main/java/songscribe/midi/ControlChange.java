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

/**
 * The controller numbers of the MIDI 1.0 Control Change message, as General MIDI uses them.
 */
public enum ControlChange {
    BANK_SELECT_MSB(0),
    DATA_ENTRY_MSB(6),
    VOLUME(7),
    PAN(10),
    EXPRESSION(11),
    BANK_SELECT_LSB(32),
    DATA_ENTRY_LSB(38),
    REVERB_SEND(91),
    CHORUS_SEND(93),
    REGISTERED_PARAMETER_LSB(100),
    REGISTERED_PARAMETER_MSB(101);

    public static final int MAX_VALUE = 127;

    private final int number;

    ControlChange(int number) {
        this.number = number;
    }

    public int number() {
        return number;
    }
}
