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

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * An instrument, as the number that selects it in the General MIDI bank.
 *
 * @param number 0 to {@value #MAX_NUMBER}
 */
public record MidiProgram(int number) {

    private static final int MAX_NUMBER = 127;

    public MidiProgram {
        if (!isValid(number)) {
            throw new IllegalArgumentException("No MIDI program has the number " + number);
        }
    }

    /**
     * The instrument in the preferences. A stored number that is no program reads as the default, as
     * {@link Prefs#getChoice} reads a value that it does not know.
     */
    public static MidiProgram chosen() {
        var stored = Prefs.getInt(PrefsKey.INSTRUMENT);

        return new MidiProgram(isValid(stored) ? stored : Prefs.getDefaultInt(PrefsKey.INSTRUMENT));
    }

    private static boolean isValid(int number) {
        return number >= 0 && number <= MAX_NUMBER;
    }
}
