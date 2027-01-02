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
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginMirroring;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.font.FontKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PageGeometryTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    private static final double SMALL_INCHES = 1;

    private static final double LARGE_INCHES = 2;

    /** One page for each side of two facing pages. */
    private static final int PAGE_COUNT = 2;

    private record ReachCase(MarginMirroring mirroring, double leftInches, double rightInches) {}

    private static Stream<ReachCase> reachCases() {
        return Arrays.stream(MarginMirroring.values()).flatMap(mirroring -> Stream.of(
            new ReachCase(mirroring, SMALL_INCHES, LARGE_INCHES),
            new ReachCase(mirroring, LARGE_INCHES, SMALL_INCHES)));
    }

    @ParameterizedTest
    @MethodSource("reachCases")
    void testTheReachPastTheContentGoesToThePrintableAreaAndStaysInItOnEveryPage(ReachCase testCase) {
        var left = inches(testCase.leftInches());
        var right = inches(testCase.rightInches());
        var margins = new PageMargins(PageMargins.DEFAULT.top(), PageMargins.DEFAULT.bottom(), left, right);
        var setup = new PageSetup(PaperSize.LETTER, margins, testCase.mirroring());
        var footer = PageFooter.withNumbersIn(FontKey.PAGE_NUMBER.builtInFont().resolve());
        var printableMarginSs = PageMargins.PRINTABLE_MARGIN.value();

        var reach = new PageGeometry(setup, footer).reachPastContent();

        var leftReachSs = reach.left().value();
        var rightReachSs = reach.right().value();

        for (var pageIndex = 0; pageIndex < PAGE_COUNT; pageIndex++) {
            var onPage = setup.marginsOn(pageIndex);

            assertThat(onPage.left().value() - leftReachSs).as("the left of page index %d", pageIndex)
                .isGreaterThanOrEqualTo(printableMarginSs - TOLERANCE_SS);
            assertThat(onPage.right().value() - rightReachSs).as("the right of page index %d", pageIndex)
                .isGreaterThanOrEqualTo(printableMarginSs - TOLERANCE_SS);
        }

        if (testCase.mirroring() == MarginMirroring.NONE) {
            assertThat(leftReachSs).isCloseTo(left.value() - printableMarginSs, within(TOLERANCE_SS));
            assertThat(rightReachSs).isCloseTo(right.value() - printableMarginSs, within(TOLERANCE_SS));
        } else {
            assertThat(leftReachSs)
                .isCloseTo(inches(SMALL_INCHES).value() - printableMarginSs, within(TOLERANCE_SS));
            assertThat(rightReachSs).isEqualTo(leftReachSs);
        }
    }

    private static Ss inches(double inches) {
        return DocumentScale.inchesToSs(inches);
    }
}
