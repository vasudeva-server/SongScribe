/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import org.jspecify.annotations.Nullable;

/**
 * How a syllable relates to the next syllable in its script.
 */
public enum SyllableEnd {
    /** The syllable ends its word. */
    WORD_END,
    /** The syllable ends its word, and a melisma starts on it. */
    MELISMA,
    /** The word continues into the next syllable through a hyphen. */
    CONTINUES,
    /** The word continues into the next syllable through a compound join. */
    CONTINUES_COMPOUND;

    public boolean continuesWord() {
        return switch (this) {
            case CONTINUES, CONTINUES_COMPOUND -> true;
            case WORD_END, MELISMA -> false;
        };
    }

    public boolean isCompound() {
        return switch (this) {
            case CONTINUES_COMPOUND -> true;
            case WORD_END, MELISMA, CONTINUES -> false;
        };
    }

    public boolean startsMelisma() {
        return switch (this) {
            case MELISMA -> true;
            case WORD_END, CONTINUES, CONTINUES_COMPOUND -> false;
        };
    }

    public boolean opensLyricSpan() {
        return switch (this) {
            case MELISMA, CONTINUES, CONTINUES_COMPOUND -> true;
            case WORD_END -> false;
        };
    }

    /**
     * The MusicXML syllabic of a syllable with this end whose previous syllable in the chain has
     * the end {@code previous}, or none when {@code previous} is null.
     */
    public Syllabic syllabicAfter(@Nullable SyllableEnd previous) {
        var beginsWord = previous == null || !previous.continuesWord();
        var continuesOn = continuesWord();

        if (beginsWord) {
            return continuesOn ? Syllabic.BEGIN : Syllabic.SINGLE;
        }

        return continuesOn ? Syllabic.MIDDLE : Syllabic.END;
    }
}
