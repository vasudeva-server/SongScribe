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

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The cleaned text of one syllable, which always has {@linkplain StringUtils#hasVisibleText visible text}.
 */
public final class SyllableText {
    private final String value;

    private SyllableText(String value) {
        this.value = value;
    }

    /**
     * @return {@code null} when {@code raw} has no {@linkplain StringUtils#hasVisibleText visible text}
     */
    public static @Nullable SyllableText from(String raw) {
        return StringUtils.hasVisibleText(raw)
            ? new SyllableText(StringUtils.processText(raw, ShortA.STRIP))
            : null;
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof SyllableText that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
