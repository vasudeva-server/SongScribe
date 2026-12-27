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

package songscribe.layout;

import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;

/**
 * Holds the last value measured for one element against one layout of a line. The layout and the
 * element are compared by identity, so a change of the element in place needs {@link #invalidate()}.
 */
public final class LayoutElementMemo<T> {

    private record Measured<T>(LayoutResult layout, StaffElement element, T value) {}

    private @Nullable Measured<T> measured = null;

    /**
     * @return the held value when it was measured for this layout and this element; otherwise what
     *     {@code measure} answers now, which is then the held value
     * @effects {@code measure} is called only when the held value is not for this layout and element
     */
    public T on(
        LayoutResult layout,
        StaffElement element,
        BiFunction<? super LayoutResult, ? super StaffElement, T> measure
    ) {
        var current = measured;

        if (current == null || current.layout() != layout || current.element() != element) {
            current = new Measured<>(layout, element, measure.apply(layout, element));
            measured = current;
        }

        return current.value();
    }

    /**
     * Call after a change of the element in place.
     *
     * @effects no value is held, so the next call of {@link #on} measures
     */
    public void invalidate() {
        measured = null;
    }
}
