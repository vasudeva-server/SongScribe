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

package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class LineBudgetTest extends UnitTest {

    // Budgets the fold is exercised at: one is its minimum, two is the general case. These
    // are inputs to the operation, not the line caps any particular field happens to use.
    private static final LineBudget ONE_LINE = new LineBudget(1);
    private static final LineBudget TWO_LINES = new LineBudget(2);

    /** Raw text, the line budget it is folded to, and what the fold promises to make of it. */
    private record FoldCase(String description, String raw, LineBudget budget, String expected) {}

    static Stream<FoldCase> foldCases() {
        return Stream.of(
            new FoldCase(
                "a blank line is dropped rather than spending the budget on it",
                "\nOne\nTwo",
                TWO_LINES,
                "One\nTwo"
            ),
            new FoldCase(
                "a blank line between two lines is dropped the same way",
                "One\n\nTwo",
                TWO_LINES,
                "One\nTwo"
            ),
            new FoldCase(
                "text ending in a break keeps it, so a break typed at the end of a line survives",
                "One\n",
                TWO_LINES,
                "One\n"
            ),
            new FoldCase(
                "a break past the budget joins its line onto the last one",
                "One\nTwo\nThree",
                TWO_LINES,
                "One\nTwo Three"
            ),
            new FoldCase(
                "a break typed at the end of the last line has no room and is not kept",
                "One\nTwo\n",
                TWO_LINES,
                "One\nTwo"
            ),
            new FoldCase(
                "a one-line budget joins everything onto one line",
                "One\nTwo\nThree",
                ONE_LINE,
                "One Two Three"
            ),
            new FoldCase(
                "a space typed on the new last line keeps the break",
                "One\n ",
                TWO_LINES,
                "One\n "
            ),
            new FoldCase(
                "a last line of invisible characters stays while there is room",
                "One\n\u200B",
                TWO_LINES,
                "One\n\u200B"
            ),
            new FoldCase(
                "a blank last line past the budget is dropped",
                "One\nTwo\n ",
                TWO_LINES,
                "One\nTwo"
            ),
            new FoldCase(
                "white space beside visible text stays",
                " One \nTwo  ",
                TWO_LINES,
                " One \nTwo  "
            ),
            new FoldCase("a text with room to spare stays as it is", "One", TWO_LINES, "One"),
            new FoldCase("one blank line alone is no text", " ", TWO_LINES, ""),
            new FoldCase(
                "text of nothing but whitespace and breaks folds to nothing",
                "  \n \t \n  ",
                TWO_LINES,
                ""
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testBlankLinesAreDroppedAndLinesPastTheBudgetJoinTheLastOne(FoldCase testCase) {
        assertThat(testCase.budget().foldWhileEditing(testCase.raw())).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testFoldWhileEditingIsIdempotent(FoldCase testCase) {
        var budget = testCase.budget();
        var once = budget.foldWhileEditing(testCase.raw());

        assertThat(budget.foldWhileEditing(once)).isEqualTo(once);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testFoldWhileEditingReadsEveryLineEndingTheSameWay(FoldCase testCase) {
        var raw = testCase.raw();
        var budget = testCase.budget();

        assertThat(List.of("\r\n", "\r", "\f", "\u0085", "\u2028")).allSatisfy(lineBreak ->
            assertThat(budget.foldWhileEditing(raw.replace("\n", lineBreak))).isEqualTo(testCase.expected()));
    }

    private record AllowedCase(String description, String text, boolean allowed) {}

    static Stream<AllowedCase> allowedCases() {
        return Stream.of(
            new AllowedCase("an empty text", "", true),
            new AllowedCase("a space in an empty text is the line the user is about to type", " ", true),
            new AllowedCase("as many lines as the budget", "One\nTwo", true),
            new AllowedCase("an empty last line", "One\n", true),
            new AllowedCase("a last line of spaces", "One\n  ", true),
            new AllowedCase("one line more than the budget", "One\nTwo\nThree", false),
            new AllowedCase("an empty last line past the budget", "One\nTwo\n", false),
            new AllowedCase("an empty line ahead of another line", "\nTwo", false),
            new AllowedCase("a line of spaces ahead of another line", " \nTwo", false),
            new AllowedCase("an empty line ahead of an empty last line", "\n", false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("allowedCases")
    void testOnlyTheLastLineWithinTheBudgetMayBeBlankWhileEditing(AllowedCase testCase) {
        assertThat(TWO_LINES.allowsWhileEditing(testCase.text())).isEqualTo(testCase.allowed());
    }
}
