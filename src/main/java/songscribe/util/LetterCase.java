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

package songscribe.util;

import java.util.Locale;

/** A letter case in which text is shown. The result does not depend on the locale. */
public enum LetterCase {

    /**
     * The first character, a whole Unicode code point, is in title case, and the rest stays as
     * given. Text that is empty, or that starts with a character that has no case, does not
     * change.
     */
    CAPITALIZED_START {
        @Override
        public String apply(String text) {
            if (text.isEmpty()) {
                return text;
            }

            var firstCodePoint = text.codePointAt(0);

            return Character.toString(Character.toTitleCase(firstCodePoint))
                + text.substring(Character.charCount(firstCodePoint));
        }
    },

    /** The whole text is in lowercase, with no exception for a Roman numeral or a name. */
    LOWER {
        @Override
        public String apply(String text) {
            return text.toLowerCase(Locale.ROOT);
        }
    };

    public abstract String apply(String text);
}
