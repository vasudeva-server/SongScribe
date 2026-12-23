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

/**
 * The gap between two adjacent columns, with the lyric on each side of it. A gap inside a pair
 * ({@link #isInsidePair}) has no lyric on either side: the one lyric of the pair lies across it.
 *
 * @param lyricBefore ends at {@code prev}; not to be read for a gap inside a pair
 * @param lyricAfter  starts at {@code curr}; not to be read for a gap inside a pair
 */
record ColumnGap(
    ElementColumn prev,
    ElementColumn curr,
    LyricPlace lyricBefore,
    LyricPlace lyricAfter) {

    /**
     * @param gapIndex the index in {@code columns} of the column on the left of the gap, which is never
     *                 the last column
     */
    static ColumnGap at(List<ElementColumn> columns, int gapIndex) {
        var currIndex = gapIndex + 1;

        return new ColumnGap(
            columns.get(gapIndex),
            columns.get(currIndex),
            LyricPlace.endingAt(columns, gapIndex),
            LyricPlace.startingAt(columns, currIndex));
    }

    /** Whether the gap lies between a paired grace note and its host. */
    boolean isInsidePair() {
        return LyricPlace.startingAt(List.of(prev, curr), 0).isPair();
    }
}
