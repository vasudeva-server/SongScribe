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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The edges that are derived from a shape, read back through the skyline: what an element with an
 * inner edge clears, and what an element with an outer edge reserves.
 */
class ShapeProfileTest extends UnitTest {

    private static final double LINE_WIDTH_SS = 100;

    /** Farther from the staff than anything in these cases, on the side below it. */
    private static final double BEYOND_SS = 100;

    private static final double CIRCLE_RADIUS_SS = 1;

    /** Coarser than the inner edge's own, so that the two cannot pass for each other. */
    private static final double OUTER_FLATNESS_SS = 0.02;

    private enum Edge {
        INNER,
        OUTER;

        /** @return the offset of the edge of {@code shape} at {@code localXSs}, if it has one there */
        OptionalDouble offsetSs(Shape shape, Direction side, double localXSs) {
            var extents = new StaffExtents(new Footprint(0, LINE_WIDTH_SS));
            var probe = new Footprint(localXSs, 0);

            // A limit that no edge reaches, so that an unchanged result means that there is none.
            var limitYSs = -side.ySign() * BEYOND_SS;
            double ySs;

            if (this == INNER) {
                extents.ySet(side, probe, 0);
                ySs = extents.clearance(side,
                    new StaffExtents.PlacedProfile(0, ShapeProfile.innerEdge(shape, side)),
                    new SupportPadding(0, 0), limitYSs);
            }
            else {
                extents.ySetProfile(
                    side, 0, ShapeProfile.outerEdge(shape, side, OUTER_FLATNESS_SS), 0);
                ySs = extents.yGet(side, probe, limitYSs);
            }

            return ySs == limitYSs
                ? OptionalDouble.empty()
                : OptionalDouble.of(-side.ySign() * ySs);
        }
    }

    private record OffsetCase(
        String description, Shape shape, Edge edge, Direction side, double localXSs,
        OptionalDouble expectedSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("offsetCases")
    void testTheEdgeFollowsTheOutlineThatFacesItsWay(OffsetCase offsetCase) {
        var offsetSs = offsetCase.edge()
            .offsetSs(offsetCase.shape(), offsetCase.side(), offsetCase.localXSs());

        assertThat(offsetSs.isPresent()).isEqualTo(offsetCase.expectedSs().isPresent());
        offsetCase.expectedSs().ifPresent(expectedSs ->
            assertThat(offsetSs.orElseThrow()).isCloseTo(expectedSs, within(TOLERANCE_SS)));
    }

    static Stream<OffsetCase> offsetCases() {
        // Flat on top, and sloped below from (1, 6) up to (5, 2).
        var triangle = new Path2D.Double();
        triangle.moveTo(1, 2);
        triangle.lineTo(5, 2);
        triangle.lineTo(1, 6);
        triangle.closePath();

        var apart = new Path2D.Double(new Rectangle2D.Double(0, 0, 1, 2));
        apart.append(new Rectangle2D.Double(3, 0, 1, 1), false);

        var stacked = new Path2D.Double(new Rectangle2D.Double(0, 0, 4, 1));
        stacked.append(new Rectangle2D.Double(1, 2, 2, 1), false);

        return Stream.of(
            sloped("below a shape above the staff", triangle, Edge.INNER, Direction.UP, 1, 1),
            sloped("farther along the slope", triangle, Edge.INNER, Direction.UP, 3, 3),
            sloped("the flat top of a shape above the staff", triangle, Edge.OUTER, Direction.UP, 3, 0),
            sloped("the flat top of a shape below the staff", triangle, Edge.INNER, Direction.DOWN, 3, 0),
            sloped("below a shape below the staff", triangle, Edge.OUTER, Direction.DOWN, 2, 2),
            sloped("a part that ends short of the box", apart, Edge.INNER, Direction.UP, 3.5, 1),
            gap("no inner edge between two parts", apart, Edge.INNER, 2),
            gap("no outer edge between two parts", apart, Edge.OUTER, 2),
            sloped("the part nearest the staff governs", stacked, Edge.INNER, Direction.UP, 2, 0),
            sloped("the farther part shows beside it", stacked, Edge.INNER, Direction.UP, 0.5, 2),
            sloped("the part farthest from the staff governs",
                stacked, Edge.OUTER, Direction.DOWN, 2, 0),
            sloped("the nearer part shows beside it", stacked, Edge.OUTER, Direction.DOWN, 0.5, 2));
    }

    @ParameterizedTest
    @MethodSource("curveCases")
    void testAnEdgeStaysWithinTwiceTheFlatnessOfACurve(Edge edge, Direction side) {
        var flatnessSs = edge == Edge.INNER ? ShapeProfile.FLATNESS_SS : OUTER_FLATNESS_SS;
        var diameterSs = CIRCLE_RADIUS_SS * 2;
        var circle = new Ellipse2D.Double(0, 0, diameterSs, diameterSs);

        DoubleStream.of(0.1, 0.5, 1.0, 1.3, 1.9).forEach(localXSs -> {
            var offsetSs = edge.offsetSs(circle, side, localXSs).orElseThrow();

            // The circle is its own mirror image, so both sides measure from the same center.
            var fromCenterSs = Math.hypot(localXSs - CIRCLE_RADIUS_SS, offsetSs - CIRCLE_RADIUS_SS);

            assertThat(fromCenterSs)
                .as("distance from the center of the point at %s", localXSs)
                .isCloseTo(CIRCLE_RADIUS_SS, within(flatnessSs * 2));
        });
    }

    static Stream<Arguments> curveCases() {
        return Arrays.stream(Edge.values()).flatMap(edge ->
            Arrays.stream(Direction.values()).map(side -> Arguments.of(edge, side)));
    }

    private static OffsetCase sloped(
        String description, Shape shape, Edge edge, Direction side, double localXSs,
        double expectedSs) {

        return new OffsetCase(
            description, shape, edge, side, localXSs, OptionalDouble.of(expectedSs));
    }

    private static OffsetCase gap(String description, Shape shape, Edge edge, double localXSs) {
        return new OffsetCase(
            description, shape, edge, Direction.UP, localXSs, OptionalDouble.empty());
    }
}
