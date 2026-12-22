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
 * @throws java.util.NoSuchElementException if {@code all} is empty
 * @throws IllegalArgumentException         if the highest region of {@code all} does not start at a
 *                                          vertical offset of 0
 */
public record MarkRegions(List<CollisionRegion> all) {

    public MarkRegions {
        all = List.copyOf(all);

        var topYSs = topYSs(all);

        if (topYSs != 0) {
            throw new IllegalArgumentException(
                "The highest collision region starts at " + topYSs + ", not at the mark's top edge");
        }
    }

    /**
     * @return the regions of a mark that is one rectangle
     */
    public static MarkRegions ofBox(double widthSs, double heightSs) {
        return new MarkRegions(List.of(new CollisionRegion(0, 0, widthSs, heightSs)));
    }

    /**
     * Moves regions measured in another vertical frame so that the highest starts at the mark's top
     * edge. A producer whose drawn content shares that frame moves the content by the same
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

    /**
     * @return the full height of the mark
     */
    public double heightSs() {
        return all.stream().mapToDouble(CollisionRegion::bottomYSs).max().orElseThrow();
    }

    /**
     * @param regions the regions, moved
     * @param topYSs  where the highest region started in the original frame
     */
    public record Aligned(MarkRegions regions, double topYSs) {
    }
}
