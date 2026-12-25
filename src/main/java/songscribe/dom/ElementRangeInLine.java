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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * A run of elements within a staff line, named by index.
 *
 * @param range not widened over paired elements
 */
public record ElementRangeInLine(Line line, ElementRange range) {

    public static ElementRangeInLine single(Line line, int elementIndex) {
        return new ElementRangeInLine(line, ElementRange.single(elementIndex));
    }

    /** Every element of {@code line} but the song's terminal; null if there is none. */
    public static @Nullable ElementRangeInLine allEffectiveElements(Line line) {
        var elementCount = line.effectiveElementCount();

        if (elementCount == 0) {
            return null;
        }

        return new ElementRangeInLine(line, new ElementRange(0, elementCount - 1));
    }

    /** A live view, as {@link Line#getElements(ElementRange)} is. */
    public List<StaffElement> elements() {
        return line.getElements(range);
    }

    public ElementLocation startLocation() {
        return new ElementLocation(line.index(), range.begin());
    }
}
