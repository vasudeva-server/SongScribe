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

package songscribe.ui.component.score;

import java.awt.Dimension;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.PaperSize;
import songscribe.ui.ViewScale.ZoomPercent;

import static org.assertj.core.api.Assertions.assertThat;

class PageSpaceTest extends UnitTest {

    private static final int ONE_PAGE = 1;

    private static final int TWO_PAGES = 2;

    private static final int SCROLL_BAR_WIDTH = 14;

    /** More than any page needs beside one that fits exactly. */
    private static final int AMPLE = 100_000;

    private static final ZoomPercent BETWEEN_THE_LIMITS = new ZoomPercent(137);

    /**
     * @param space the size of the space, from the pages at {@code pagePercent}
     */
    private record FitCase(
        String description,
        int pageCount,
        ZoomPercent pagePercent,
        Function<PageStack, Dimension> space,
        ZoomPercent expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static ZoomPercent onePercentBelow(ZoomPercent percent) {
        return new ZoomPercent(percent.value() - 1);
    }

    private static Function<PageStack, Dimension> onePageAnd(Dimension extra) {
        return pageStack -> sum(pageStack.pageSize(), extra);
    }

    private static Function<PageStack, Dimension> allPagesAnd(Dimension extra) {
        return pageStack -> sum(pageStack.size(), extra);
    }

    private static Dimension sum(Dimension size, Dimension extra) {
        return new Dimension(size.width + extra.width, size.height + extra.height);
    }

    private static Stream<FitCase> fitCases() {
        var percent = BETWEEN_THE_LIMITS;
        var below = onePercentBelow(percent);

        return Stream.of(
            new FitCase("one page fits exactly", ONE_PAGE, percent, onePageAnd(new Dimension()), percent),
            new FitCase("the width limits", ONE_PAGE, percent, onePageAnd(new Dimension(0, AMPLE)), percent),
            new FitCase("the height limits", ONE_PAGE, percent, onePageAnd(new Dimension(AMPLE, 0)), percent),
            new FitCase("one pixel too narrow", ONE_PAGE, percent, onePageAnd(new Dimension(-1, AMPLE)), below),
            new FitCase("one pixel too low", ONE_PAGE, percent, onePageAnd(new Dimension(AMPLE, -1)), below),
            new FitCase("two pages leave room for the scroll bar", TWO_PAGES, percent,
                onePageAnd(new Dimension(SCROLL_BAR_WIDTH, 0)), percent),
            new FitCase("two pages lack one pixel for the scroll bar", TWO_PAGES, percent,
                onePageAnd(new Dimension(SCROLL_BAR_WIDTH - 1, 0)), below),
            new FitCase("two pages that need no scroll bar", TWO_PAGES, percent,
                onePageAnd(new Dimension(0, AMPLE)), percent),
            new FitCase("two pages exactly as high as the space need no scroll bar", TWO_PAGES, percent,
                allPagesAnd(new Dimension()), percent),
            new FitCase("two pages one pixel higher than the space need the scroll bar", TWO_PAGES, percent,
                allPagesAnd(new Dimension(0, -1)), below),
            new FitCase("too small for the lowest percent", ONE_PAGE, ZoomPercent.MIN,
                onePageAnd(new Dimension(-1, -1)), ZoomPercent.MIN),
            new FitCase("larger than the highest percent needs", ONE_PAGE, ZoomPercent.MAX,
                onePageAnd(new Dimension(AMPLE, AMPLE)), ZoomPercent.MAX)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fitCases")
    void testThePercentIsTheHighestAtWhichAWholePageFits(FitCase testCase) {
        for (var paperSize : PaperSize.values()) {
            var measured = PageStacks.of(paperSize, testCase.pagePercent(), testCase.pageCount());
            var pageSpace = new PageSpace(testCase.space().apply(measured), SCROLL_BAR_WIDTH);

            for (var shown : new ZoomPercent[] {ZoomPercent.MIN, ZoomPercent.NATURAL, ZoomPercent.MAX}) {
                assertThat(pageSpace.highestPercentFor(PageStacks.of(paperSize, shown, testCase.pageCount())))
                    .as("%s, shown at %s", paperSize, shown)
                    .isEqualTo(testCase.expected());
            }
        }
    }
}
