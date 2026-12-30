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

package songscribe.shape;

/**
 * The distance from one copy of a repeated shape to the next.
 *
 * @param ss greater than 0
 */
public record TileAdvance(double ss) {

    // A span is built from two edges, so a span exactly n tiles wide can measure a rounding
    // error short of n advances.
    private static final double WHOLE_TILE_TOLERANCE = 1e-9;

    /**
     * @param lengthSs can be negative
     * @return how many whole advances fit in the length. A length a rounding error short of a whole
     *     number of advances holds that whole number. The result is 0 for a length shorter than one
     *     advance, a negative length included.
     */
    public int wholeIn(double lengthSs) {
        return (int) Math.max(0, Math.floor(lengthSs / ss + WHOLE_TILE_TOLERANCE));
    }
}
