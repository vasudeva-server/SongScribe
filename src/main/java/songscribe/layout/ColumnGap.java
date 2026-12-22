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

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The gap between two adjacent columns, with the column on each far side, because the syllable of
 * a grace note and its host reaches across both of their columns.
 *
 * @param beforePrev {@code null} when {@code prev} is the first column of the line
 * @param afterCurr  {@code null} when {@code curr} is the last column of the line
 */
record ColumnGap(
    ElementColumn prev,
    ElementColumn curr,
    @Nullable ElementColumn beforePrev,
    @Nullable ElementColumn afterCurr) {

    /**
     * @param gapIndex the index in {@code columns} of the column on the left of the gap, which is never
     *                 the last column
     */
    static ColumnGap at(List<ElementColumn> columns, int gapIndex) {
        var currIndex = gapIndex + 1;

        return new ColumnGap(
            columns.get(gapIndex),
            columns.get(currIndex),
            gapIndex > 0 ? columns.get(gapIndex - 1) : null,
            currIndex + 1 < columns.size() ? columns.get(currIndex + 1) : null);
    }
}
