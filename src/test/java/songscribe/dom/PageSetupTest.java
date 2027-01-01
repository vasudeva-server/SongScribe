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

package songscribe.dom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PageSetupTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    private static final double INNER_INCHES = 1;

    private static final double OUTER_INCHES = 2;

    private record PageCase(
        PaperSize paper, MarginMirroring mirroring, int pageIndex, double leftInches, double rightInches) {}

    private static Stream<PageCase> pageCases() {
        return Arrays.stream(PaperSize.values()).flatMap(paper -> Stream.of(
            new PageCase(paper, MarginMirroring.NONE, 0, INNER_INCHES, OUTER_INCHES),
            new PageCase(paper, MarginMirroring.NONE, 1, INNER_INCHES, OUTER_INCHES),
            new PageCase(paper, MarginMirroring.FIRST_PAGE_RIGHT, 0, INNER_INCHES, OUTER_INCHES),
            new PageCase(paper, MarginMirroring.FIRST_PAGE_RIGHT, 1, OUTER_INCHES, INNER_INCHES),
            new PageCase(paper, MarginMirroring.FIRST_PAGE_LEFT, 0, OUTER_INCHES, INNER_INCHES),
            new PageCase(paper, MarginMirroring.FIRST_PAGE_LEFT, 1, INNER_INCHES, OUTER_INCHES)));
    }

    @ParameterizedTest
    @MethodSource("pageCases")
    void testTheMarginsLieAsThePageLiesAndFillThePaperWithTheLine(PageCase testCase) {
        var paper = testCase.paper();
        var stored = new PageMargins(
            PageMargins.DEFAULT.top(), PageMargins.DEFAULT.bottom(), inches(INNER_INCHES), inches(OUTER_INCHES));
        var pageSetup = new PageSetup(paper, stored, testCase.mirroring());

        var margins = pageSetup.marginsOn(testCase.pageIndex());

        var left = margins.left().value();
        var right = margins.right().value();
        assertThat(left).isCloseTo(inches(testCase.leftInches()).value(), within(TOLERANCE_SS));
        assertThat(right).isCloseTo(inches(testCase.rightInches()).value(), within(TOLERANCE_SS));
        assertThat(left + pageSetup.lineWidth().value() + right)
            .isCloseTo(paper.width().value(), within(TOLERANCE_SS));
        assertThat(margins.top()).isEqualTo(stored.top());
        assertThat(margins.bottom()).isEqualTo(stored.bottom());
    }

    private record ReportCase(
        String description, MarginMirroring mirroring, PageMargins stated, List<ChangeReason> reasons) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<ReportCase> reportCases() {
        return Stream.of(
            new ReportCase("legal margins", MarginMirroring.NONE, margins(0.5, 0.75, 0.5, 0.5), List.of()),
            new ReportCase("legal mirrored margins", MarginMirroring.FIRST_PAGE_RIGHT,
                margins(0.5, 0.75, 1, 0.5), List.of()),
            new ReportCase("a small top", MarginMirroring.NONE, margins(0.1, 0.75, 0.5, 0.5),
                List.of(tooSmall(MarginName.TOP))),
            new ReportCase("a small bottom", MarginMirroring.NONE, margins(0.5, 0.1, 0.5, 0.5),
                List.of(tooSmall(MarginName.BOTTOM))),
            new ReportCase("a small left", MarginMirroring.NONE, margins(0.5, 0.75, 0.1, 0.5),
                List.of(tooSmall(MarginName.LEFT))),
            new ReportCase("a small right", MarginMirroring.NONE, margins(0.5, 0.75, 0.5, 0.1),
                List.of(tooSmall(MarginName.RIGHT))),
            new ReportCase("a small inner", MarginMirroring.FIRST_PAGE_RIGHT, margins(0.5, 0.75, 0.1, 0.5),
                List.of(tooSmall(MarginName.INSIDE))),
            new ReportCase("a small outer", MarginMirroring.FIRST_PAGE_LEFT, margins(0.5, 0.75, 0.5, 0.1),
                List.of(tooSmall(MarginName.OUTSIDE))),
            new ReportCase("a short line", MarginMirroring.NONE, margins(0.5, 0.75, 2, 3),
                List.of(ChangeReason.General.MARGINS_LEAVE_SHORT_LINE)),
            new ReportCase("a low content", MarginMirroring.NONE, margins(5, 5.5, 0.5, 0.5),
                List.of(ChangeReason.General.MARGINS_LEAVE_LOW_CONTENT)),
            new ReportCase("every reason at once", MarginMirroring.NONE, margins(12, 0.1, 0.1, 9),
                List.of(
                    tooSmall(MarginName.BOTTOM),
                    tooSmall(MarginName.LEFT),
                    ChangeReason.General.MARGINS_LEAVE_SHORT_LINE,
                    ChangeReason.General.MARGINS_LEAVE_LOW_CONTENT)));
    }

    private static ChangeReason tooSmall(MarginName name) {
        return new ChangeReason.MarginTooSmall(name);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reportCases")
    void testThePageSetupOfAFileReportsWhyItsMarginsChanged(ReportCase testCase) {
        var stated = new PageSetupDraft(PaperSize.LETTER, testCase.stated(), testCase.mirroring());
        var reported = new ArrayList<RecordedChange>();

        var pageSetup = PageSetup.ofFile(stated, reported::add);

        assertThat(reported).extracting(RecordedChange::reason)
            .containsExactlyInAnyOrderElementsOf(testCase.reasons());
        assertThat(pageSetup).isEqualTo(new PageSetup(
            PaperSize.LETTER, MarginLimits.legal(PaperSize.LETTER, stated.margins()), testCase.mirroring()));
    }

    private static PageMargins margins(double top, double bottom, double left, double right) {
        return new PageMargins(inches(top), inches(bottom), inches(left), inches(right));
    }

    private static Ss inches(double inches) {
        return DocumentScale.inchesToSs(inches);
    }
}
