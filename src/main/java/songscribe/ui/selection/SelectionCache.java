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

package songscribe.ui.selection;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementRangeInLine;

/**
 * A value derived from one run of elements, kept until a different run asks for it or the
 * owner invalidates it. Equal runs can hold different elements after an edit, so the owner
 * invalidates the value after each one.
 */
final class SelectionCache<V> {

    private record Entry<V>(ElementRangeInLine elementRange, V value) {}

    private @Nullable Entry<V> entry = null;

    /** The cached value when {@code elementRange} equals the one it came from, else a fresh one from {@code derive}. */
    V get(ElementRangeInLine elementRange, Function<? super ElementRangeInLine, ? extends V> derive) {
        var current = entry;

        if (current == null || !current.elementRange().equals(elementRange)) {
            current = new Entry<>(elementRange, derive.apply(elementRange));
            entry = current;
        }

        return current.value();
    }

    void invalidate() {
        entry = null;
    }
}
