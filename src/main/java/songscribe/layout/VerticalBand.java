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
 * A vertical span in staff spaces, screen-down: {@code topSs} is never numerically greater than
 * {@code bottomSs}.
 */
public record VerticalBand(double topSs, double bottomSs) {

    public VerticalBand {
        if (topSs > bottomSs) {
            throw new IllegalArgumentException("band top " + topSs + " is below its bottom " + bottomSs);
        }
    }

    /** @return the least band that holds both, with the gap between them when they are apart */
    public VerticalBand union(VerticalBand other) {
        return new VerticalBand(Math.min(topSs, other.topSs), Math.max(bottomSs, other.bottomSs));
    }

    public VerticalBand shiftedBy(double offsetSs) {
        return new VerticalBand(topSs + offsetSs, bottomSs + offsetSs);
    }

    /**
     * @return how far the two bands overlap; 0 when they only touch, and negative, the size of the
     *     gap, when they are apart
     */
    public double overlapSs(VerticalBand other) {
        return Math.min(bottomSs, other.bottomSs) - Math.max(topSs, other.topSs);
    }
}
