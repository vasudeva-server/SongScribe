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

package songscribe.ui.component.score;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.font.FontKey;
import songscribe.layout.PageFooter;
import songscribe.layout.PageGeometry;
import songscribe.layout.PageNumbering;
import songscribe.ui.ViewScale;
import songscribe.ui.ZoomStop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PageStackTest extends UnitTest {

    private static final int ONE_PAGE = 1;

    private static final int TWO_PAGES = 2;

    private static final int MANY_PAGES = 7;

    /** Less than the height of a gap. */
    private static final int OFF_PAPER = 5;

    private static final double ROUNDING = 1e-6;

    private record StackCase(PaperSize pageSize, ZoomStop zoomStop, int pageCount) {

        PageStack stack() {
            var footer = PageFooter.withNumbersIn(FontKey.PAGE_NUMBER.builtInFont().resolve());
            var geometry = new PageGeometry(PageSetup.ofNewSong(pageSize), footer);
            var footerRows = geometry.footerRows(PageNumbering.EVERY_SONG, pageCount);

            return new PageStack(footerRows, geometry, ViewScale.at(zoomStop.getPercent()));
        }

        @Override
        public String toString() {
            return pageSize + " at " + zoomStop + ", " + pageCount + " pages";
        }
    }

    private static Stream<StackCase> stacks() {
        return Stream.of(PaperSize.values()).flatMap(pageSize ->
            Stream.of(ZoomStop.values()).flatMap(zoomStop ->
                Stream.of(ONE_PAGE, TWO_PAGES, MANY_PAGES)
                    .map(pageCount -> new StackCase(pageSize, zoomStop, pageCount))));
    }

    private static List<Rectangle> pagesOf(PageStack stack) {
        return IntStream.range(0, stack.pageCount()).mapToObj(stack::pageBounds).toList();
    }

    private static int bottomOf(Rectangle page) {
        return page.y + page.height;
    }

    private static Point centerOf(Rectangle page) {
        return new Point((int) page.getCenterX(), (int) page.getCenterY());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stacks")
    void testThePagesAreOneGapApartAndTheLastEndsAtTheHeightOfTheStack(StackCase testCase) {
        var stack = testCase.stack();
        var pages = pagesOf(stack);

        assertThat(pages).allSatisfy(page -> assertThat(page.getSize()).isEqualTo(stack.pageSize()));
        assertThat(pages.getFirst().getLocation()).isEqualTo(new Point());
        assertThat(stack.gap()).isPositive();
        assertThat(IntStream.range(1, pages.size())
            .map(i -> pages.get(i).y - bottomOf(pages.get(i - 1)))
            .boxed())
            .allSatisfy(gap -> assertThat(gap).isEqualTo(stack.gap()));
        assertThat(Stream.of(ZoomStop.values())
            .map(zoomStop -> new StackCase(testCase.pageSize(), zoomStop, testCase.pageCount()).stack().gap()))
            .containsOnly(stack.gap());
        assertThat(stack.size().height).isEqualTo(bottomOf(pages.getLast()));
        assertThat(stack.size().width).isEqualTo(stack.pageSize().width);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stacks")
    void testAPointInAPageFindsThatPageAndAPointInAGapFindsNone(StackCase testCase) {
        var stack = testCase.stack();
        var pages = pagesOf(stack);

        for (var i = 0; i < pages.size(); i++) {
            var page = pages.get(i);

            assertThat(stack.pageAt(page.getLocation())).isEqualTo(i);
            assertThat(stack.pageAt(centerOf(page))).isEqualTo(i);
            assertThat(stack.pageAt(new Point(page.width - 1, bottomOf(page) - 1))).isEqualTo(i);

            // The first and the last row of pixels below the page: the gap, or outside the stack.
            var nextTop = i + 1 < pages.size() ? pages.get(i + 1).y : bottomOf(page) + 1;
            assertThat(stack.pageAt(new Point(0, bottomOf(page)))).isNull();
            assertThat(stack.pageAt(new Point(0, nextTop - 1))).isNull();
        }

        assertThat(stack.pageAt(new Point(0, -1))).isNull();
        assertThat(stack.pageAt(new Point(-1, 0))).isNull();
        assertThat(stack.pageAt(new Point(stack.size().width, 0))).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stacks")
    void testTheNearestPageToAYAboveInAndBelowTheStack(StackCase testCase) {
        var stack = testCase.stack();
        var pages = pagesOf(stack);
        var height = stack.size().height;

        assertThat(stack.pageNearestTo(-height)).isZero();
        assertThat(stack.pageNearestTo(-1)).isZero();

        for (var i = 0; i < pages.size(); i++) {
            var page = pages.get(i);

            assertThat(stack.pageNearestTo(page.y)).isEqualTo(i);
            assertThat(stack.pageNearestTo(bottomOf(page) - 1)).isEqualTo(i);
            assertThat(stack.pageNearestTo(bottomOf(page))).isEqualTo(i);

            if (i + 1 < pages.size()) {
                assertThat(stack.pageNearestTo(pages.get(i + 1).y - 1)).isEqualTo(i);
            }
        }

        assertThat(stack.pageNearestTo(2 * height)).isEqualTo(testCase.pageCount() - 1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stacks")
    void testAZoomKeepsAPointOnItsPlaceOnThePaperAndAPointOffThePaperAtItsDistance(StackCase testCase) {
        var stack = testCase.stack();
        var pages = pagesOf(stack);

        for (var zoomStop : ZoomStop.values()) {
            var zoomed = new StackCase(testCase.pageSize(), zoomStop, testCase.pageCount()).stack();
            var ratio = zoomStop.getPercent().ratioTo(testCase.zoomStop().getPercent());

            for (var i = 0; i < pages.size(); i++) {
                var page = pages.get(i);
                var zoomedTop = zoomed.pageBounds(i).y;
                var center = centerOf(page);
                var inGap = new Point(0, bottomOf(page) + OFF_PAPER);

                var zoomedCenter = stack.placeIn(zoomed, center);

                assertThat(zoomedCenter.getX()).isCloseTo(center.x * ratio, within(ROUNDING));
                assertThat(zoomedCenter.getY()).isCloseTo(zoomedTop + (center.y - page.y) * ratio, within(ROUNDING));
                assertThat(stack.placeIn(zoomed, inGap).getY())
                    .isCloseTo(zoomedTop + page.height * ratio + OFF_PAPER, within(ROUNDING));
            }

            assertThat(stack.placeIn(zoomed, new Point(0, -OFF_PAPER)).getY()).isCloseTo(-OFF_PAPER, within(ROUNDING));
        }
    }
}
