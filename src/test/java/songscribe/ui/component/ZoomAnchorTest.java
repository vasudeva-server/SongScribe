/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui.component;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Where the score view scrolls after a zoom. */
class ZoomAnchorTest extends UnitTest {

    /** Far enough from the score's top left that no ratio below reaches an edge. */
    private static final Rectangle VIEWPORT = new Rectangle(1000, 2000, 801, 600);

    private static final Dimension AMPLE_SCROLL_RANGE = new Dimension(100_000, 100_000);

    private static final List<Point> POINTERS =
        List.of(new Point(1000, 2000), new Point(1237, 2411), new Point(1800, 2599));

    private static final List<Double> RATIOS = List.of(0.5, 0.93, 1.01, 1.73, 8.0);

    private static final List<Point> SCORE_ORIGINS = List.of(new Point(0, 0), new Point(37, 12));

    private static final double HALF_A_PIXEL = 0.5;
    private static final double FLOATING_POINT_ERROR = 1e-9;

    private record ZoomCase(double ratio, Point scoreOrigin) {}

    private record PointerCase(Point pointer, ZoomCase zoom) {}

    private static Stream<ZoomCase> zoomCases() {
        return RATIOS.stream().flatMap(ratio -> SCORE_ORIGINS.stream().map(origin -> new ZoomCase(ratio, origin)));
    }

    private static Stream<PointerCase> pointerCases() {
        return POINTERS.stream().flatMap(pointer -> zoomCases().map(zoom -> new PointerCase(pointer, zoom)));
    }

    @ParameterizedTest
    @MethodSource("pointerCases")
    void testThePointOfTheScoreUnderThePointerKeepsItsPlace(PointerCase testCase) {
        var pointer = testCase.pointer();

        assertKeepsItsPlace(ZoomAnchor.atPointer(pointer, VIEWPORT), pointer, testCase.zoom());
    }

    @ParameterizedTest
    @MethodSource("zoomCases")
    void testWithoutAPointerThePointAtTheCenterOfTheTopEdgeKeepsItsPlace(ZoomCase testCase) {
        var centerOfTopEdge = new Point(VIEWPORT.x + VIEWPORT.width / 2, VIEWPORT.y);

        assertKeepsItsPlace(ZoomAnchor.withoutPointer(VIEWPORT), centerOfTopEdge, testCase);
    }

    private static Point2D scaled(Point point, double ratio) {
        return new Point2D.Double(point.x * ratio, point.y * ratio);
    }

    private static void assertKeepsItsPlace(ZoomAnchor anchor, Point scorePoint, ZoomCase zoom) {
        var ratio = zoom.ratio();
        var scoreOrigin = zoom.scoreOrigin();
        var scrollPosition =
            anchor.scrollPositionAfterZoom(scaled(anchor.scorePoint(), ratio), scoreOrigin, AMPLE_SCROLL_RANGE);
        var tolerance = within(HALF_A_PIXEL + FLOATING_POINT_ERROR);

        assertThat(scoreOrigin.x + scorePoint.x * ratio - scrollPosition.x)
            .as("horizontal place in the viewport")
            .isCloseTo(scorePoint.x - VIEWPORT.x, tolerance);
        assertThat(scoreOrigin.y + scorePoint.y * ratio - scrollPosition.y)
            .as("vertical place in the viewport")
            .isCloseTo(scorePoint.y - VIEWPORT.y, tolerance);
    }

    private record EdgeCase(String description, Point pointer, double ratio, Dimension scrollRange, Point expected) {}

    private static final Rectangle VIEWPORT_NEAR_THE_EDGES = new Rectangle(300, 200, 800, 600);

    /** Without an edge, the first pointer scrolls to (700, 500) at ratio 2, and to (100, 50) at ratio 0.5. */
    private static Stream<EdgeCase> edgeCases() {
        var pointer = new Point(400, 300);

        return Stream.of(
            new EdgeCase("inside every edge", pointer, 2, new Dimension(1000, 1000), new Point(700, 500)),
            new EdgeCase("past the right edge", pointer, 2, new Dimension(600, 1000), new Point(600, 500)),
            new EdgeCase("past the bottom edge", pointer, 2, new Dimension(1000, 400), new Point(700, 400)),
            new EdgeCase("past the left edge", new Point(800, 300), 0.5, new Dimension(1000, 1000), new Point(0, 50)),
            new EdgeCase("past the top edge", new Point(400, 700), 0.5, new Dimension(1000, 1000), new Point(100, 0)),
            new EdgeCase("page shorter than the viewport", pointer, 2, new Dimension(1000, 0), new Point(700, 0)),
            new EdgeCase("page smaller than the viewport", pointer, 0.5, new Dimension(0, 0), new Point(0, 0))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("edgeCases")
    void testAPositionPastAnEdgeStopsAtThatEdge(EdgeCase testCase) {
        var anchor = ZoomAnchor.atPointer(testCase.pointer(), VIEWPORT_NEAR_THE_EDGES);

        var zoomedPoint = scaled(testCase.pointer(), testCase.ratio());
        assertThat(anchor.scrollPositionAfterZoom(zoomedPoint, new Point(0, 0), testCase.scrollRange()))
            .isEqualTo(testCase.expected());
    }
}
