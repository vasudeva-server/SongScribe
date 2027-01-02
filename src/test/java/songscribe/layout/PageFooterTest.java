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

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.font.FontKey;
import songscribe.font.InkBounds;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PageFooterTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    /** Pages on both sides, whose numbers have one, two and three digits. */
    private static final List<Integer> PAGE_INDEXES = List.of(0, 1, 9, 10, 99, 100);

    /** The narrowest line of a song, and one twice as wide. */
    private static final List<Ss> STRIP_WIDTHS =
        List.of(MarginLimits.LEAST_LINE_WIDTH, new Ss(MarginLimits.LEAST_LINE_WIDTH.value() * 2));

    private static final double INSIDE_INCHES = 1.5;

    private static final double OUTSIDE_INCHES = 0.5;

    /** The page whose number is the first of three digits. */
    private static final int THREE_DIGIT_PAGE_INDEX = 99;

    private static final String EVERY_DIGIT = "0123456789";

    private static final double SPACE_ABOVE_FOOTER_INCHES = 0.25;

    /** The ink of a label, from the left edge and the top of the paper, in staff spaces. */
    private record Ink(String text, double left, double right, double top, double bottom) {

        double center() {
            return (left + right) / 2;
        }

        static Ink of(PageFooter.Label label, PageFooter.Row row) {
            InkBounds bounds = TextMeasurement.inkBounds(label.text(), label.font());
            var left = label.originX().value() + DocumentScale.pxToSs(bounds.leftBearing());
            var baseline = row.baseline().value();

            return new Ink(
                label.text(),
                left,
                left + DocumentScale.pxToSs(bounds.width()),
                baseline - DocumentScale.pxToSs(bounds.aboveBaseline()),
                baseline + DocumentScale.pxToSs(bounds.belowBaseline()));
        }
    }

    /** From the left. */
    private static List<Ink> inksOf(PageFooter.Row row) {
        return Stream.concat(Stream.of(row.copyrightLine()), Stream.ofNullable(row.number()))
            .map(label -> Ink.of(label, row))
            .sorted(Comparator.comparingDouble(Ink::left))
            .toList();
    }

    private static PageFooter builtInFooter() {
        return PageFooter.withNumbersIn(FontKey.PAGE_NUMBER.builtInFont().resolve());
    }

    private static PageFooter greatestSizeFooter() {
        var font = FontKey.PAGE_NUMBER.builtInFont().withSize(FontKey.PAGE_NUMBER.sizes().greatest());

        return PageFooter.withNumbersIn(font.resolve());
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAllRowsHaveOneBaselineAsLowAsThePrintableAreaAllows(PaperSize paper) {
        var setup = PageSetup.ofNewSong(paper);
        var bottom = paper.height().value() - PageMargins.PRINTABLE_MARGIN.value();

        for (var footer : footers()) {
            var baseline = footer.placeWithoutNumber(setup, PAGE_INDEXES.getFirst()).baseline();

            for (int pageIndex : PAGE_INDEXES) {
                var withoutNumber = footer.placeWithoutNumber(setup, pageIndex);
                var withNumber = footer.placeWithNumber(setup, pageIndex);

                assertThat(List.of(withoutNumber, withNumber)).extracting(PageFooter.Row::baseline)
                    .as("the baselines of page index %d", pageIndex)
                    .containsOnly(baseline);
                assertThat(inksOf(withoutNumber))
                    .allSatisfy(ink -> assertThat(ink.bottom()).isLessThanOrEqualTo(bottom + TOLERANCE_SS));
                assertThat(inksOf(withNumber).stream().mapToDouble(Ink::bottom).max().orElseThrow())
                    .isCloseTo(bottom, within(TOLERANCE_SS));
            }
        }
    }

    /** One with numbers of the built-in size, and one with numbers of the greatest size. */
    private static List<PageFooter> footers() {
        return List.of(builtInFooter(), greatestSizeFooter());
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testANumberOfTheGreatestSizeFitsBesideTheCopyrightLineOnTheNarrowestLineAndBelowTheContent(PaperSize paper) {
        var side = new Ss((paper.width().value() - MarginLimits.LEAST_LINE_WIDTH.value()) / 2);
        var margins = new PageMargins(PageMargins.DEFAULT.top(), PageMargins.LEAST_BOTTOM_MARGIN, side, side);
        var setup = new PageSetup(paper, margins, MarginMirroring.NONE);
        var footer = greatestSizeFooter();
        var content = new PageGeometry(setup, footer).contentArea(THREE_DIGIT_PAGE_INDEX);
        var contentBottom = content.top().value() + content.height().value();

        var inks = inksOf(footer.placeWithNumber(setup, THREE_DIGIT_PAGE_INDEX));

        assertThat(inks.getFirst().right()).isLessThan(inks.getLast().left());
        assertThat(inks)
            .allSatisfy(ink -> assertThat(ink.top()).isGreaterThanOrEqualTo(contentBottom - TOLERANCE_SS));
    }

    @ParameterizedTest
    @MethodSource("stripPageIndexes")
    void testTheRowOfAStripReachesBothEndsAndFillsItsInkHeight(int pageIndex) {
        for (var footer : footers()) {
            for (var width : STRIP_WIDTHS) {
                var row = footer.placeAcross(width, pageIndex);
                var copyright = Ink.of(row.copyrightLine(), row);
                var numberLabel = Objects.requireNonNull(row.number());
                var digits = Ink.of(new PageFooter.Label(EVERY_DIGIT, numberLabel.font(), new Ss(0)), row);

                assertThat(copyright.text()).isEqualTo(Strings.SONG_COPYRIGHT_NOTICE.get());
                assertThat(numberLabel.text()).isEqualTo(String.valueOf(pageIndex + 1));
                assertThat(copyright.left()).isCloseTo(0, within(TOLERANCE_SS));
                assertThat(Ink.of(numberLabel, row).right()).isCloseTo(width.value(), within(TOLERANCE_SS));
                assertThat(Math.min(copyright.top(), digits.top())).isCloseTo(0, within(TOLERANCE_SS));
                assertThat(Math.max(copyright.bottom(), digits.bottom()))
                    .isCloseTo(footer.inkHeight().value(), within(TOLERANCE_SS));
            }

            assertThat(STRIP_WIDTHS.stream().map(width -> footer.placeAcross(width, pageIndex).baseline()).distinct())
                .as("the baselines of the strips")
                .hasSize(1);
        }
    }

    private static List<Integer> stripPageIndexes() {
        return PAGE_INDEXES;
    }

    /** A larger font of the copyright line, or a larger built-in font of the page number, can break this. */
    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testTheLeastBottomMarginLeavesSpaceBetweenTheContentAndTheFooter(PaperSize paper) {
        var margins = PageMargins.DEFAULT.with(MarginPosition.BOTTOM, PageMargins.LEAST_BOTTOM_MARGIN);
        var setup = new PageSetup(paper, margins, MarginMirroring.NONE);
        var footer = builtInFooter();
        var content = new PageGeometry(setup, footer).contentArea(0);
        var highestInk = content.top().value() + content.height().value()
            + DocumentScale.inchesToSs(SPACE_ABOVE_FOOTER_INCHES).value();

        for (var row : List.of(footer.placeWithoutNumber(setup, 0), footer.placeWithNumber(setup, 0))) {
            assertThat(inksOf(row))
                .allSatisfy(ink -> assertThat(ink.top()).isGreaterThanOrEqualTo(highestInk - TOLERANCE_SS));
        }
    }

    private record PageCase(PaperSize paper, MarginMirroring mirroring, int pageIndex) {

        private PageSetup setup() {
            var margins = new PageMargins(
                PageMargins.DEFAULT.top(), PageMargins.DEFAULT.bottom(),
                DocumentScale.inchesToSs(INSIDE_INCHES), DocumentScale.inchesToSs(OUTSIDE_INCHES));

            return new PageSetup(paper, margins, mirroring);
        }

        /** Whether the inner margin of the page is the left one. */
        private boolean isInsideAtLeft() {
            var isOddNumber = pageIndex % 2 == 0;

            return switch (mirroring) {
                case NONE -> true;
                case FIRST_PAGE_RIGHT -> isOddNumber;
                case FIRST_PAGE_LEFT -> !isOddNumber;
            };
        }

        private double left() {
            return DocumentScale.inchesToSs(isInsideAtLeft() ? INSIDE_INCHES : OUTSIDE_INCHES).value();
        }

        private double right() {
            var margin = DocumentScale.inchesToSs(isInsideAtLeft() ? OUTSIDE_INCHES : INSIDE_INCHES);

            return paper.width().value() - margin.value();
        }
    }

    private static Stream<PageCase> pageCases() {
        return Arrays.stream(PaperSize.values()).flatMap(paper -> Arrays.stream(MarginMirroring.values())
            .flatMap(mirroring -> PAGE_INDEXES.stream().map(index -> new PageCase(paper, mirroring, index))));
    }

    @ParameterizedTest
    @MethodSource("pageCases")
    void testTheCopyrightLineOfAPageWithNoNumberIsCenteredBetweenTheMargins(PageCase testCase) {
        var footer = builtInFooter();
        var row = footer.placeWithoutNumber(testCase.setup(), testCase.pageIndex());

        assertThat(inksOf(row)).singleElement().satisfies(ink -> {
            assertThat(ink.text()).isEqualTo(Strings.SONG_COPYRIGHT_NOTICE.get());
            assertThat(ink.center())
                .isCloseTo((testCase.left() + testCase.right()) / 2, within(TOLERANCE_SS));
        });
    }

    @ParameterizedTest
    @MethodSource("pageCases")
    void testTheCopyrightLineIsAtTheInsideMarginAndTheNumberAtTheOutside(PageCase testCase) {
        var footer = builtInFooter();
        var copyrightLine = Strings.SONG_COPYRIGHT_NOTICE.get();
        var number = String.valueOf(testCase.pageIndex() + 1);
        var inks = inksOf(footer.placeWithNumber(testCase.setup(), testCase.pageIndex()));

        assertThat(inks).extracting(Ink::text).containsExactlyElementsOf(testCase.isInsideAtLeft()
            ? List.of(copyrightLine, number)
            : List.of(number, copyrightLine));
        assertThat(inks.getFirst().left()).isCloseTo(testCase.left(), within(TOLERANCE_SS));
        assertThat(inks.getLast().right()).isCloseTo(testCase.right(), within(TOLERANCE_SS));
        assertThat(inks.getFirst().right()).isLessThan(inks.getLast().left());
    }
}
