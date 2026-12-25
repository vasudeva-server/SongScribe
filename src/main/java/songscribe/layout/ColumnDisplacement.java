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

/**
 * A move of a run of a line's elements to the right, to show the room that an insertion will take.
 *
 * @param untilIndex the index of the first element after the run, which keeps its place, or the element
 *                   count when none does
 */
public record ColumnDisplacement(int fromIndex, int untilIndex, double shiftSs) {

    public double shiftSsAt(int elementIndex) {
        return elementIndex >= fromIndex && elementIndex < untilIndex ? shiftSs : 0;
    }
}
