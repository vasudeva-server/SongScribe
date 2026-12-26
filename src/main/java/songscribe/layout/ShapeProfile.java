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

import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;

/**
 * Derives an element's inner and outer edges from the real outline of a {@link Shape} rather than
 * from its bounding box. Anything with a genuinely flat edge should use
 * {@link StaffExtents.InnerProfile#flat} or {@link StaffExtents.OuterProfile#flat} instead of
 * paying for this.
 * <p>
 * A shape is given in staff spaces with Y down. Its outline has some width and does not cross
 * itself.
 */
public final class ShapeProfile {

    /**
     * Flattening tolerance for the outline's curves, in staff spaces — an order of magnitude below
     * the smallest padding the profile is ever compared against (a script's 0.1 ss horizon padding),
     * so flattening never decides a placement.
     */
    public static final double FLATNESS_SS = 0.01;

    private ShapeProfile() {
    }

    /**
     * @param side the side of the staff the shape is on
     * @return the edge of {@code shape} that faces the staff, as offsets from the side of its
     *     bounding box nearest the staff, growing outward, with x measured from the box's left
     *     edge
     * @invariant at each X, the offset is that of the part of the outline nearest the staff, and
     *     where no part of the outline is, there is no edge. At a curve the edge departs from the
     *     outline by at most twice {@value #FLATNESS_SS} staff spaces, measured across the curve.
     */
    public static StaffExtents.InnerProfile innerEdge(Shape shape, Direction side) {
        return new StaffExtents.InnerProfile(boundary(shape, side.opposite(), FLATNESS_SS));
    }

    /**
     * @param side the side of the staff the shape is on
     * @return the edge of {@code shape} that faces away from the staff, as offsets from the side
     *     of its bounding box farthest from the staff, growing inward, with x measured from the
     *     box's left edge
     * @invariant at each X, the offset is that of the part of the outline farthest from the staff,
     *     and where no part of the outline is, there is no edge. At a curve the edge departs from
     *     the outline by at most twice {@code flatnessSs}, measured across the curve.
     */
    public static StaffExtents.OuterProfile outerEdge(
        Shape shape, Direction side, double flatnessSs) {

        return new StaffExtents.OuterProfile(boundary(shape, side, flatnessSs));
    }

    /** @param facing the way the boundary faces */
    private static List<StaffExtents.Segment> boundary(
        Shape shape, Direction facing, double flatnessSs) {

        var edges = flattenToEdges(shape, flatnessSs);
        var bounds = shape.getBounds2D();
        var breakXs = distinctSortedXs(edges);
        var runs = new ArrayList<Run>();
        Edge currentEdge = null;

        // One segment per run of intervals governed by the same outline edge. The envelope over such
        // a run *is* that edge, so extending the run rather than emitting a segment per breakpoint
        // is exact — and it collapses the wedge's long straight arm, which the opposite boundary's
        // vertices would otherwise chop into dozens of collinear pieces.
        for (var i = 0; i < breakXs.size() - 1; i++) {
            var startXSs = breakXs.get(i);
            var endXSs = breakXs.get(i + 1);
            var governing = governingEdge(edges, (startXSs + endXSs) / 2.0, facing);

            // Parts of an outline need not overlap in x, and the edge keeps the gap between them.
            if (governing == null) {
                continue;
            }

            if (governing != currentEdge) {
                runs.add(new Run(startXSs));
                currentEdge = governing;
            }

            var run = runs.getLast();
            run.endXSs = endXSs;
            run.startYSs = governing.yAt(run.startXSs);
            run.endYSs = governing.yAt(endXSs);
        }

        return toSegments(runs, bounds, facing);
    }

    /**
     * The offsets are renormalized so the minimum is exactly zero, since flattening can leave the
     * extreme a hair inside the true bounding edge and nudge an element that ought not to move.
     */
    private static List<StaffExtents.Segment> toSegments(
        List<Run> runs, Rectangle2D bounds, Direction facing) {

        var minOffsetSs = Double.MAX_VALUE;

        for (var run : runs) {
            minOffsetSs = Math.min(minOffsetSs, offsetSs(run.startYSs, bounds, facing));
            minOffsetSs = Math.min(minOffsetSs, offsetSs(run.endYSs, bounds, facing));
        }

        var segments = new ArrayList<StaffExtents.Segment>(runs.size());
        var originXSs = bounds.getMinX();

        for (var run : runs) {
            segments.add(new StaffExtents.Segment(
                run.startXSs - originXSs,
                run.endXSs - originXSs,
                offsetSs(run.startYSs, bounds, facing) - minOffsetSs,
                offsetSs(run.endYSs, bounds, facing) - minOffsetSs));
        }

        return segments;
    }

    private static final class Run {

        private final double startXSs;
        private double endXSs;
        private double startYSs;
        private double endYSs;

        private Run(double startXSs) {
            this.startXSs = startXSs;
        }
    }

    /** The result is non-negative and zero where the outline touches its box. */
    private static double offsetSs(double ySs, Rectangle2D bounds, Direction facing) {
        var offsetSs = facing.isDown() ? bounds.getMaxY() - ySs : ySs - bounds.getMinY();

        // Flattening can push a point a hair past the true bound; a negative offset is meaningless.
        return Math.max(offsetSs, 0.0);
    }

    private static @Nullable Edge governingEdge(
        List<Edge> edges, double xSs, Direction facing) {

        Edge governing = null;
        var extremeYSs = 0.0;

        for (var edge : edges) {
            if (!edge.spans(xSs)) {
                continue;
            }

            var ySs = edge.yAt(xSs);

            if (governing == null || (facing.isDown() ? ySs > extremeYSs : ySs < extremeYSs)) {
                governing = edge;
                extremeYSs = ySs;
            }
        }

        return governing;
    }

    private static List<Double> distinctSortedXs(List<Edge> edges) {
        var xs = new TreeSet<Double>();

        for (var edge : edges) {
            xs.add(edge.x0Ss());
            xs.add(edge.x1Ss());
        }

        return List.copyOf(xs);
    }

    private static List<Edge> flattenToEdges(Shape shape, double flatnessSs) {
        var edges = new ArrayList<Edge>();
        var iterator = shape.getPathIterator(null, flatnessSs);
        var coords = new double[6];
        var subpathStart = new Point2D.Double();
        var current = subpathStart;

        while (!iterator.isDone()) {
            switch (iterator.currentSegment(coords)) {
                case PathIterator.SEG_MOVETO -> {
                    subpathStart = new Point2D.Double(coords[0], coords[1]);
                    current = subpathStart;
                }
                case PathIterator.SEG_LINETO -> {
                    var next = new Point2D.Double(coords[0], coords[1]);
                    addEdge(edges, current, next);
                    current = next;
                }
                case PathIterator.SEG_CLOSE -> {
                    addEdge(edges, current, subpathStart);
                    current = subpathStart;
                }
            }

            iterator.next();
        }

        return edges;
    }

    private static void addEdge(List<? super Edge> edges, Point2D from, Point2D to) {
        if (from.getX() == to.getX()) {
            return;
        }

        var left = from.getX() < to.getX() ? from : to;
        var right = left == from ? to : from;

        edges.add(new Edge(left.getX(), left.getY(), right.getX(), right.getY()));
    }

    private record Edge(double x0Ss, double y0Ss, double x1Ss, double y1Ss) {

        boolean spans(double xSs) {
            return xSs >= x0Ss && xSs <= x1Ss;
        }

        double yAt(double xSs) {
            var t = Math.clamp((xSs - x0Ss) / (x1Ss - x0Ss), 0.0, 1.0);
            return y0Ss + t * (y1Ss - y0Ss);
        }
    }
}
