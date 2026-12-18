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

package songscribe.dom;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;

/**
 * The name of an undo step, in the words the Edit menu shows after "Undo" and "Redo". A name is
 * made only from a {@link Strings} key, so a key never shows in the menu as a name.
 */
public final class OpName {

    private final String text;

    private OpName(String text) {
        this.text = text;
    }

    /** @param key a {@link Strings} key whose text is literal */
    public static OpName of(String key) {
        return new OpName(Strings.get(key));
    }

    /** @param key a {@link Strings} key whose text is a {@code MessageFormat} pattern over {@code args} */
    public static OpName of(String key, Object... args) {
        return new OpName(Strings.get(key, args));
    }

    public String text() {
        return text;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof OpName name && text.equals(name.text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }
}
