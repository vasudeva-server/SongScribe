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

class MarginLimitsTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    private static final double PRINTABLE_INCHES = DocumentScale.ssToInches(PageMargins.PRINTABLE_MARGIN);

    private static final double LEAST_BOTTOM_INCHES = DocumentScale.ssToInches(PageMargins.LEAST_BOTTOM_MARGIN);

    private static final double LEAST_LINE_INCHES = DocumentScale.ssToInches(MarginLimits.LEAST_LINE_WIDTH);

    private static final double LEAST_HEIGHT_INCHES = DocumentScale.ssToInches(MarginLimits.LEAST_CONTENT_HEIGHT);

    /** Four margins in inches. */
    private record Inches(double top, double bottom, double left, double right) {

        PageMargins toMargins() {
            return new PageMargins(
                MarginLimitsTest.inches(top), MarginLimitsTest.inches(bottom),
                MarginLimitsTest.inches(left), MarginLimitsTest.inches(right));
        }
    }

    private record LegalCase(String description, PaperSize paper, Inches stated, Inches expected) {

        @Override
        public String toString() {
            return description + " on " + paper;
        }
    }

    private static Stream<LegalCase> legalCases() {
        return Arrays.stream(PaperSize.values()).flatMap(paper -> legalCasesOn(paper).stream());
    }

    private static List<LegalCase> legalCasesOn(PaperSize paper) {
        var width = paper.widthInches();
        var height = paper.heightInches();
        // What the two side margins and the two others add up to when they leave exactly the least room.
        var sides = width - LEAST_LINE_INCHES;
        var ends = height - LEAST_HEIGHT_INCHES;
        var legal = new Inches(0.5, 0.75, 0.5, 0.5);
        var cases = new ArrayList<LegalCase>();

        cases.add(unchanged(paper, "legal margins", legal));
        cases.add(unchanged(paper, "each margin at its least value",
            new Inches(PRINTABLE_INCHES, LEAST_BOTTOM_INCHES, PRINTABLE_INCHES, PRINTABLE_INCHES)));
        cases.add(unchanged(paper, "a line and a content of exactly the least size",
            new Inches(1, ends - 1, 1, sides - 1)));
        cases.add(new LegalCase("the top below its least", paper,
            new Inches(0.1, 0.75, 0.5, 0.5), new Inches(PRINTABLE_INCHES, 0.75, 0.5, 0.5)));
        cases.add(new LegalCase("the bottom below its least", paper,
            new Inches(0.5, 0.5, 0.5, 0.5), new Inches(0.5, LEAST_BOTTOM_INCHES, 0.5, 0.5)));
        cases.add(new LegalCase("the left below its least", paper,
            new Inches(0.5, 0.75, 0.1, 0.5), new Inches(0.5, 0.75, PRINTABLE_INCHES, 0.5)));
        cases.add(new LegalCase("the right below its least", paper,
            new Inches(0.5, 0.75, 0.5, 0.1), new Inches(0.5, 0.75, 0.5, PRINTABLE_INCHES)));
        cases.add(new LegalCase("negative margins", paper,
            new Inches(-1, -1, -1, -1),
            new Inches(PRINTABLE_INCHES, LEAST_BOTTOM_INCHES, PRINTABLE_INCHES, PRINTABLE_INCHES)));
        cases.add(new LegalCase("side margins that leave a short line", paper,
            new Inches(0.5, 0.75, 2, 3), new Inches(0.5, 0.75, (sides - 1) / 2, (sides + 1) / 2)));
        cases.add(new LegalCase("side margins that leave no line", paper,
            new Inches(0.5, 0.75, 5, 6), new Inches(0.5, 0.75, (sides - 1) / 2, (sides + 1) / 2)));
        cases.add(new LegalCase("top and bottom margins that leave a low content", paper,
            new Inches(5, 5.5, 0.5, 0.5), new Inches((ends - 0.5) / 2, (ends + 0.5) / 2, 0.5, 0.5)));
        cases.add(new LegalCase("top and bottom margins that leave no content", paper,
            new Inches(7, 8, 0.5, 0.5), new Inches((ends - 1) / 2, (ends + 1) / 2, 0.5, 0.5)));
        cases.add(new LegalCase("a side margin that reaches its least value", paper,
            new Inches(0.5, 0.75, 0.3, 7),
            new Inches(0.5, 0.75, PRINTABLE_INCHES, sides - PRINTABLE_INCHES)));
        cases.add(new LegalCase("a bottom margin that reaches its least value", paper,
            new Inches(12, 0.7, 0.5, 0.5),
            new Inches(ends - LEAST_BOTTOM_INCHES, LEAST_BOTTOM_INCHES, 0.5, 0.5)));
        cases.add(new LegalCase("all of these at once", paper,
            new Inches(12, 0.1, -1, 9),
            new Inches(
                ends - LEAST_BOTTOM_INCHES, LEAST_BOTTOM_INCHES, PRINTABLE_INCHES, sides - PRINTABLE_INCHES)));

        return cases;
    }

    private static LegalCase unchanged(PaperSize paper, String description, Inches margins) {
        return new LegalCase(description, paper, margins, margins);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("legalCases")
    void testSmallMarginsAreRaisedAndOppositeMarginsShrinkEquallyUntilOneIsAtItsLeast(LegalCase testCase) {
        var paper = testCase.paper();

        var result = MarginLimits.legal(paper, testCase.stated().toMargins());

        var expected = testCase.expected().toMargins();

        for (var position : MarginPosition.values()) {
            var margin = result.at(position);
            var description = "the margin %s, which is %s".formatted(position, margin);

            assertThat(margin.value()).as(description)
                .isCloseTo(expected.at(position).value(), within(TOLERANCE_SS));
            assertThat(margin.isAtLeast(MarginLimits.least(position))).as(description).isTrue();
        }

        assertThat(result.widthLeftOn(paper).isAtLeast(MarginLimits.LEAST_LINE_WIDTH)).isTrue();
        assertThat(result.heightLeftOn(paper).isAtLeast(MarginLimits.LEAST_CONTENT_HEIGHT)).isTrue();
        assertThat(MarginLimits.legal(paper, result)).isEqualTo(result);
    }

    private record JudgmentCase(
        String description, PaperSize paper, Inches margins, List<MarginPosition> tooSmall,
        boolean isLineTooShort, boolean isContentTooLow) {

        @Override
        public String toString() {
            return description + " on " + paper;
        }
    }

    private static Stream<JudgmentCase> judgmentCases() {
        return Arrays.stream(PaperSize.values()).flatMap(paper -> {
            var sides = paper.widthInches() - LEAST_LINE_INCHES;

            return Stream.of(
                new JudgmentCase("nothing wrong", paper,
                    new Inches(0.5, 0.75, 0.5, 0.5), List.of(), false, false),
                new JudgmentCase("a small top", paper,
                    new Inches(0.1, 0.75, 0.5, 0.5), List.of(MarginPosition.TOP), false, false),
                new JudgmentCase("a small bottom", paper,
                    new Inches(0.5, 0.5, 0.5, 0.5), List.of(MarginPosition.BOTTOM), false, false),
                new JudgmentCase("a small left", paper,
                    new Inches(0.5, 0.75, 0.1, 0.5), List.of(MarginPosition.LEFT), false, false),
                new JudgmentCase("a small right", paper,
                    new Inches(0.5, 0.75, 0.5, 0.1), List.of(MarginPosition.RIGHT), false, false),
                new JudgmentCase("a short line", paper,
                    new Inches(0.5, 0.75, 2, 3), List.of(), true, false),
                new JudgmentCase("a low content", paper,
                    new Inches(5, 5.5, 0.5, 0.5), List.of(), false, true),
                new JudgmentCase("a short line and a low content", paper,
                    new Inches(5, 5.5, 2, 3), List.of(), true, true),
                // The stated sides leave 0.05 inch more than the least line, and the raise takes more.
                new JudgmentCase("a small left whose raise makes the line too short", paper,
                    new Inches(0.5, 0.75, 0.1, sides - 0.15), List.of(MarginPosition.LEFT), true, false));
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("judgmentCases")
    void testTheJudgmentNamesTheSmallMarginsAndWhatIsTooShortOnceTheyAreRaised(JudgmentCase testCase) {
        var paper = testCase.paper();
        var margins = testCase.margins().toMargins();

        var judgment = MarginLimits.judge(paper, margins);

        assertThat(judgment.tooSmall()).isEqualTo(testCase.tooSmall());
        assertThat(judgment.isLineTooShort()).as("the line is too short").isEqualTo(testCase.isLineTooShort());
        assertThat(judgment.isContentTooLow()).as("the content is too low").isEqualTo(testCase.isContentTooLow());
        assertThat(judgment.isLegal()).as("the margins are legal").isEqualTo(judgment.legal().equals(margins));
    }

    private static Ss inches(double inches) {
        return DocumentScale.inchesToSs(inches);
    }
}
