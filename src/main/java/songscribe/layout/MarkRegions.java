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
 * The collision regions of one composite mark, which together reserve its space in vertical
 * stacking. A mark has at least one region, and its highest region starts at the mark's top edge,
 * so that the Y at which the mark is placed is the top edge of its reservation.
 *
 * @param all the regions, each offset from the mark's top-left corner
 * @throws IllegalArgumentException if {@code all} is empty, or its highest region does not start at
 *                                  a vertical offset of 0
 */
public record MarkRegions(List<CollisionRegion> all) {

    public MarkRegions {
        all = List.copyOf(all);

        if (all.isEmpty()) {
            throw new IllegalArgumentException("A mark has at least one collision region");
        }

        var topYSs = all.stream().mapToDouble(CollisionRegion::yOffsetSs).min().orElseThrow();

        if (topYSs != 0) {
            throw new IllegalArgumentException(
                "The highest collision region starts at " + topYSs + ", not at the mark's top edge");
        }
    }
}
