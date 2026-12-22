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
 * stacking. A mark has at least one region. Its highest region starts at the mark's top edge, so
 * that the Y at which the mark is placed is the top edge of its reservation, and its leftmost
 * region starts at the mark's left edge, so that the X at which the mark is placed is the left edge
 * of its reservation.
 *
 * @param all the regions, each offset from the top-left corner of the mark's ink: its X offset
 *            rightward from the left edge, and its Y offset downward from the top edge. A list
 *            that is empty, whose highest region does not start at a vertical offset of 0, or
 *            whose leftmost region does not start at a horizontal offset of 0, is rejected.
 */
public record MarkRegions(List<CollisionRegion> all) {

    public MarkRegions {
        all = List.copyOf(all);

        var topYSs = topYSs(all);

        if (topYSs != 0) {
            throw new IllegalArgumentException(
                "The highest collision region starts at " + topYSs + ", not at the mark's top edge");
        }

        var leftXSs = all.stream().mapToDouble(CollisionRegion::xOffsetSs).min().orElseThrow();

        if (leftXSs != 0) {
            throw new IllegalArgumentException(
                "The leftmost collision region starts at " + leftXSs + ", not at the mark's left edge");
        }
    }

    /**
     * A producer whose drawn content shares the regions' frame must move the content by the same
     * {@link Aligned#topYSs}, or the reservation and the ink part.
     *
     * @param regions not empty
     */
    public static Aligned topAligned(List<CollisionRegion> regions) {
        var topYSs = topYSs(regions);

        return new Aligned(
            new MarkRegions(regions.stream().map(region -> region.translateYSs(-topYSs)).toList()),
            topYSs);
    }

    private static double topYSs(List<CollisionRegion> regions) {
        return regions.stream().mapToDouble(CollisionRegion::yOffsetSs).min().orElseThrow();
    }

    public double heightSs() {
        return all.stream().mapToDouble(CollisionRegion::bottomYSs).max().orElseThrow();
    }

    public double widthSs() {
        return all.stream().mapToDouble(CollisionRegion::rightXSs).max().orElseThrow();
    }

    /**
     * @param topYSs where the highest region started in the original frame
     */
    public record Aligned(MarkRegions regions, double topYSs) {
    }
}
