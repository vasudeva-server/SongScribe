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

package songscribe.hit;

import java.awt.Shape;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;

/**
 * Every clickable area of one staff line, immutable once built.
 *
 * <p>Coordinates are in the layout space of the line, which {@link songscribe.layout} defines.
 */
public final class HitRegistry {

    /** How far past the right and the bottom edge of its shape a region still takes a click. */
    public static final DocPx INCLUSIVE_EDGE_MARGIN = new DocPx(1.0);

    private static final double INCLUSIVE_EDGE_MARGIN_SS = DocumentScale.toSs(INCLUSIVE_EDGE_MARGIN).value();

    private final List<HitRegion> regions;

    private HitRegistry(List<HitRegion> regions) {
        this.regions = regions;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Of the regions containing the point, the highest {@link HitPriority} wins; equal
     * priorities fall to the smallest bounding-box area of the shape. The order in which regions are
     * added does not change the answer, except between two regions equal in both priority and
     * bounding-box area, where either may win.
     * <p>
     * A region contains a point that is inside its shape, or that is less than
     * {@link #INCLUSIVE_EDGE_MARGIN} past the right or the bottom edge of the shape. The margin is
     * there because {@link Shape#contains(Point2D)} leaves out the right and the bottom edge.
     *
     * @param pointSs in layout space. A point in view pixels finds the wrong target or none.
     * @return the winning region's target, or {@code null} if no region contains the point
     */
    public @Nullable HitTarget hitTest(Point2D.Double pointSs) {
        HitRegion best = null;
        var bestArea = 0.0;

        for (var region : regions) {
            if (!region.holds(pointSs)) {
                continue;
            }

            var bounds = region.shapeSs().getBounds2D();
            var area = bounds.getWidth() * bounds.getHeight();

            if (best != null && !winsOver(region, area, best, bestArea)) {
                continue;
            }

            best = region;
            bestArea = area;
        }

        return best == null ? null : best.target();
    }

    private static boolean winsOver(HitRegion region, double area, HitRegion best, double bestArea) {
        var rank = region.target().priority().rank();
        var bestRank = best.target().priority().rank();

        if (rank != bestRank) {
            return rank > bestRank;
        }

        return area < bestArea;
    }

    private record HitRegion(Shape shapeSs, HitTarget target) {

        boolean holds(Point2D.Double pointSs) {
            // The shape is less than one margin left of and above the point when it reaches into the
            // square whose right bottom corner is the point.
            return shapeSs.contains(pointSs) || shapeSs.intersects(
                pointSs.x - INCLUSIVE_EDGE_MARGIN_SS,
                pointSs.y - INCLUSIVE_EDGE_MARGIN_SS,
                INCLUSIVE_EDGE_MARGIN_SS,
                INCLUSIVE_EDGE_MARGIN_SS);
        }
    }

    public static final class Builder {

        private final List<HitRegion> regions = new ArrayList<>();

        /** The caller does not change {@code shapeSs} afterwards, because the registry keeps it. */
        public Builder add(Shape shapeSs, HitTarget target) {
            regions.add(new HitRegion(shapeSs, target));
            return this;
        }

        public HitRegistry build() {
            return new HitRegistry(List.copyOf(regions));
        }
    }
}
