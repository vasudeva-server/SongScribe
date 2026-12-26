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
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocumentScale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Of the regions that contain a point, {@link HitRegistry#hitTest} answers the target of the one
 * with the highest priority, and among equal priorities the one whose bounding box is smallest. A
 * region of any shape also contains a point that is less than
 * {@link HitRegistry#INCLUSIVE_EDGE_MARGIN} past its right or its bottom edge. Each row is asked
 * with its regions added in both orders.
 */
class HitRegistryTest extends UnitTest {

    private static final double SMALL_SIDE = 4;
    private static final double MEDIUM_SIDE = 8;
    private static final double LARGE_SIDE = 10;

    private static final double MARGIN_SS = DocumentScale.toSs(HitRegistry.INCLUSIVE_EDGE_MARGIN).value();

    private static final HitTarget LOWER = new HitTarget.StaffLine();

    private static final HitTarget HIGHER = new HitTarget.SongTempo();

    /** The same priority as {@link #HIGHER}. */
    private static final HitTarget SAME = new HitTarget.Attribution();

    private static final Point2D.Double INSIDE_EVERY_REGION = new Point2D.Double(1, 1);

    private static Shape square(double side) {
        return new Rectangle2D.Double(0, 0, side, side);
    }

    /** A triangle with half the area of its bounding box, which is a square of {@code side}. */
    private static Shape lowerLeftTriangle(double side) {
        var path = new Path2D.Double();
        path.moveTo(0, 0);
        path.lineTo(0, side);
        path.lineTo(side, side);
        path.closePath();

        return path;
    }

    private record Region(Shape shapeSs, HitTarget target) { }

    /**
     * @param regions   the regions that the registry holds
     * @param pointSs   the point asked about
     * @param expected  the target answered, or {@code null} when no region contains the point
     */
    private record HitCase(
        String description, List<Region> regions, Point2D.Double pointSs, @Nullable HitTarget expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<HitCase> hitCases() {
        return Stream.concat(overlapCases(), Stream.of(
            marginCases("a rectangle", square(SMALL_SIDE)),
            marginCases("a path", new Path2D.Double(square(SMALL_SIDE)))).flatMap(cases -> cases));
    }

    /** @param shapeSs has its right and its bottom edge at {@link #SMALL_SIDE} */
    private static Stream<HitCase> marginCases(String shapeName, Shape shapeSs) {
        var regions = List.of(new Region(shapeSs, HIGHER));
        var insideMargin = SMALL_SIDE + MARGIN_SS / 2;
        var outsideMargin = SMALL_SIDE + MARGIN_SS * 2;

        return Stream.of(
            new HitCase(shapeName + " is hit inside the margin past its right edge",
                regions, new Point2D.Double(insideMargin, 1), HIGHER),
            new HitCase(shapeName + " is hit inside the margin past its bottom edge",
                regions, new Point2D.Double(1, insideMargin), HIGHER),
            new HitCase(shapeName + " is not hit outside the margin past its right edge",
                regions, new Point2D.Double(outsideMargin, 1), null),
            new HitCase(shapeName + " is not hit outside the margin past its bottom edge",
                regions, new Point2D.Double(1, outsideMargin), null)
        );
    }

    private static Stream<HitCase> overlapCases() {
        return Stream.of(
            new HitCase("no region holds the point",
                List.of(new Region(square(SMALL_SIDE), LOWER)),
                new Point2D.Double(SMALL_SIDE + 1, SMALL_SIDE + 1), null),
            new HitCase("the higher priority wins although its region is larger",
                List.of(new Region(square(SMALL_SIDE), LOWER), new Region(square(LARGE_SIDE), HIGHER)),
                INSIDE_EVERY_REGION, HIGHER),
            new HitCase("the smaller bounding box wins among equal priorities",
                List.of(new Region(square(LARGE_SIDE), HIGHER), new Region(square(SMALL_SIDE), SAME)),
                INSIDE_EVERY_REGION, SAME),
            new HitCase("the bounding box decides, not the area of the shape",
                List.of(new Region(lowerLeftTriangle(LARGE_SIDE), HIGHER), new Region(square(MEDIUM_SIDE), SAME)),
                new Point2D.Double(1, MEDIUM_SIDE - 1), SAME),
            new HitCase("a point in the bounding box but outside the shape is not a hit",
                List.of(new Region(lowerLeftTriangle(LARGE_SIDE), HIGHER)),
                new Point2D.Double(LARGE_SIDE - 1, 1), null),
            new HitCase("a point outside a region falls to the region that holds it",
                List.of(new Region(lowerLeftTriangle(LARGE_SIDE), HIGHER), new Region(square(LARGE_SIDE), LOWER)),
                new Point2D.Double(LARGE_SIDE - 1, 1), LOWER)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hitCases")
    void testTheAnswerFollowsPriorityThenBoundingBoxAreaInAnyOrderOfAdding(HitCase testCase) {
        assertThat(registryOf(testCase.regions()).hitTest(testCase.pointSs())).isEqualTo(testCase.expected());
        assertThat(registryOf(testCase.regions().reversed()).hitTest(testCase.pointSs()))
            .isEqualTo(testCase.expected());
    }

    private static HitRegistry registryOf(List<Region> regions) {
        var builder = HitRegistry.builder();
        regions.forEach(region -> builder.add(region.shapeSs(), region.target()));

        return builder.build();
    }
}
