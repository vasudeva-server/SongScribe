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

package songscribe.util;

import java.awt.Font;
import java.awt.FontMetrics;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.util.StringUtils.ShortA;

import static org.assertj.core.api.Assertions.assertThat;

class StringUtilsTest extends UnitTest {

    private static final int CHARACTER_WIDTH_VIEW_PX = 10;
    private static final int FONT_SIZE = 12;

    /**
     * Metrics in which every character is exactly {@link #CHARACTER_WIDTH_VIEW_PX} wide, so a
     * line's width is its character count and each case's expected split can be read off
     * the text. A real font would make the same cases depend on which faces the machine
     * running the suite happens to have.
     */
    private static final FontMetrics FIXED_WIDTH_METRICS = new FontMetrics(
        new Font(Font.DIALOG, Font.PLAIN, FONT_SIZE)
    ) {
        @Override
        public int stringWidth(String text) {
            return text.length() * CHARACTER_WIDTH_VIEW_PX;
        }
    };

    /**
     * @param maxWidthColumns the width to wrap at, in characters, so a row reads against
     *                        its own text rather than against a pixel count
     */
    private record WrapCase(
        String description,
        String text,
        int maxWidthColumns,
        List<String> expectedLines
    ) {

        List<String> wrap() {
            return StringUtils.wrapText(
                text,
                FIXED_WIDTH_METRICS,
                maxWidthColumns * CHARACTER_WIDTH_VIEW_PX
            );
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wrapCases")
    void testWrapTextSplitsTextIntoBalancedLines(WrapCase testCase) {
        assertThat(testCase.wrap()).containsExactlyElementsOf(testCase.expectedLines());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wrapCases")
    void testWrapTextKeepsEveryWordInOrder(WrapCase testCase) {
        assertThat(String.join(" ", testCase.wrap()))
            .isEqualTo(
                StringUtils.collapseMultipleSpaces(
                    StringUtils.stripLinefeeds(testCase.text().strip())
                )
            );
    }

    static Stream<WrapCase> wrapCases() {
        return Stream.of(
            new WrapCase(
                "text narrower than the width stays on one line",
                "one two",
                20,
                List.of("one two")
            ),
            new WrapCase(
                // Greedy would fill the first line and leave "cc" alone below it.
                "an even split beats filling the first line",
                "aaaaaa bbbbbb cc",
                13,
                List.of("aaaaaa", "bbbbbb cc")
            ),
            new WrapCase(
                "equally even splits keep the longer line on top",
                "aaaa bbbb cccc",
                9,
                List.of("aaaa bbbb", "cccc")
            ),
            new WrapCase(
                "a word too wide to fit takes a line of its own",
                "aa bbbbbbbbbb cc",
                5,
                List.of("aa", "bbbbbbbbbb", "cc")
            ),
            new WrapCase(
                "a repeated word survives on both lines",
                "the sun and the moon",
                12,
                List.of("the sun and", "the moon")
            ),
            new WrapCase(
                "whitespace runs collapse and the text is stripped",
                "  the   quick  ",
                20,
                List.of("the quick")
            ),
            new WrapCase(
                "text of nothing but whitespace yields one empty line",
                "   ",
                20,
                List.of("")
            ),
            new WrapCase("empty text yields one empty line", "", 20, List.of("")),
            new WrapCase(
                // Both words fit on one line at this width, so only the break splits them.
                "a line break ends a line the width would have kept together",
                "one\ntwo",
                20,
                List.of("one", "two")
            ),
            new WrapCase(
                "each hard-broken segment is balance-wrapped on its own",
                "aaaaaa bbbbbb cc\ndd",
                13,
                List.of("aaaaaa", "bbbbbb cc", "dd")
            ),
            new WrapCase(
                "a blank segment between breaks yields no line",
                "  the   \n\n quick  brown \n",
                20,
                List.of("the", "quick brown")
            ),
            new WrapCase(
                "text of nothing but breaks yields one empty line",
                "\n \n",
                20,
                List.of("")
            )
        );
    }

    // Budgets the fold is exercised at: one is its minimum, two is the general case. These
    // are inputs to the operation, not the line caps any particular field happens to use.
    private static final int ONE_LINE_BUDGET = 1;
    private static final int TWO_LINE_BUDGET = 2;

    /** Raw text, the line budget it is folded to, and what the fold promises to make of it. */
    private record FoldCase(String description, String raw, int maxLines, String expected) {}

    static Stream<FoldCase> foldCases() {
        return Stream.of(
            new FoldCase(
                "a blank line is dropped rather than spending the budget on it",
                "\nOne\nTwo",
                TWO_LINE_BUDGET,
                "One\nTwo"
            ),
            new FoldCase(
                "a blank line between two lines is dropped the same way",
                "One\n\nTwo",
                TWO_LINE_BUDGET,
                "One\nTwo"
            ),
            new FoldCase(
                "text ending in a break keeps it, so a break typed at the end of a line survives",
                "One\n",
                TWO_LINE_BUDGET,
                "One\n"
            ),
            new FoldCase(
                "a break past the budget joins its line onto the last one",
                "One\nTwo\nThree",
                TWO_LINE_BUDGET,
                "One\nTwo Three"
            ),
            new FoldCase(
                "a break typed at the end of the last line has no room and is not kept",
                "One\nTwo\n",
                TWO_LINE_BUDGET,
                "One\nTwo"
            ),
            new FoldCase(
                "a one-line budget joins everything onto one line",
                "One\nTwo\nThree",
                ONE_LINE_BUDGET,
                "One Two Three"
            ),
            new FoldCase(
                "text of nothing but whitespace and breaks folds to nothing",
                "  \n \t \n  ",
                TWO_LINE_BUDGET,
                ""
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testBlankLinesAreDroppedAndLinesPastTheBudgetJoinTheLastOne(FoldCase testCase) {
        assertThat(StringUtils.foldSurplusLineBreaks(testCase.raw(), testCase.maxLines()))
            .isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testFoldSurplusLineBreaksIsIdempotent(FoldCase testCase) {
        var once = StringUtils.foldSurplusLineBreaks(testCase.raw(), testCase.maxLines());

        assertThat(StringUtils.foldSurplusLineBreaks(once, testCase.maxLines())).isEqualTo(once);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foldCases")
    void testFoldSurplusLineBreaksReadsEveryLineEndingTheSameWay(FoldCase testCase) {
        var raw = testCase.raw();

        assertThat(StringUtils.foldSurplusLineBreaks(raw.replace("\n", "\r\n"), testCase.maxLines()))
            .isEqualTo(testCase.expected());
        assertThat(StringUtils.foldSurplusLineBreaks(raw.replace("\n", "\r"), testCase.maxLines()))
            .isEqualTo(testCase.expected());
    }

    /**
     * @param kept     what {@code raw} cleans to under {@link ShortA#KEEP}
     * @param stripped what {@code raw} cleans to under {@link ShortA#STRIP}
     */
    private record ProcessTextCase(String description, String raw, String kept, String stripped) {

        String expectedUnder(ShortA shortA) {
            return switch (shortA) {
                case KEEP -> kept;
                case STRIP -> stripped;
            };
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /** One character at each end of each range of the Char production, and one outside each end. */
    @Test
    void testOnlyTheCharactersThatAnXmlDocumentCannotHoldAreRemoved() {
        var storable = List.of(
            "\t", "\n", "\r", " ", "퟿", "", "�", "𐀀", "􏿿");
        var unstorable = List.of(
            "\0", "\b", "\u000B", "\f", "\u000E", "\u001F", "\uD800", "\uDFFF", "￾", "￿");

        assertThat(storable).allSatisfy(character ->
            assertThat(StringUtils.removeUnstorableCharacters("a" + character + "b")).isEqualTo("a" + character + "b"));
        assertThat(unstorable).allSatisfy(character ->
            assertThat(StringUtils.removeUnstorableCharacters("a" + character + "b")).isEqualTo("ab"));
    }

    private record VisibleTextCase(String description, String text, boolean visible) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<VisibleTextCase> visibleTextCases() {
        return Stream.of(
            new VisibleTextCase("empty text", "", false),
            new VisibleTextCase("white space", " \t\n\r\u0085\u3000", false),
            new VisibleTextCase("no-break spaces", "\u00A0\u2007\u202F", false),
            new VisibleTextCase("control characters", "\u0001\u007F", false),
            new VisibleTextCase("format characters", "\u00AD\u200B\u200D\uFEFF", false),
            new VisibleTextCase("characters that a file cannot hold", "\uD800\uFFFE\uFFFF", false),
            new VisibleTextCase("Hangul fillers", "\u115F\u1160\u3164\uFFA0", false),
            new VisibleTextCase("the blank braille pattern", "\u2800", false),
            new VisibleTextCase("a combining grapheme joiner and a variation selector", "\u034F\uFE0F", false),
            new VisibleTextCase("a letter followed by a variation selector", "a\uFE0F", true),
            new VisibleTextCase("a letter among invisible characters", "\u00A0a\u200B", true),
            new VisibleTextCase("punctuation alone", ".", true),
            new VisibleTextCase("a character beyond the basic plane", "\uD834\uDD1E", true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("visibleTextCases")
    void testTextIsVisibleOnlyWhenSomeCharacterShowsOnThePage(VisibleTextCase testCase) {
        assertThat(StringUtils.hasVisibleText(testCase.text())).isEqualTo(testCase.visible());
    }

    private record VisibleLinesCase(String description, String text, List<String> expectedLines) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<VisibleLinesCase> visibleLinesCases() {
        return Stream.of(
            new VisibleLinesCase(
                "a space in front of a character that a file cannot hold is removed with it",
                "one \uFFFE\ntwo\t\u0001",
                List.of("one", "two")
            ),
            new VisibleLinesCase(
                "a line of only invisible text is dropped",
                "one\n\u00A0\u200B\ntwo",
                List.of("one", "two")
            ),
            new VisibleLinesCase(
                "white space at the start of a line stays",
                "  one\n\ttwo",
                List.of("  one", "\ttwo")
            ));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("visibleLinesCases")
    void testVisibleLinesAreStorableAndStrippedOnlyAtTheirEnd(VisibleLinesCase testCase) {
        assertThat(StringUtils.visibleLines(testCase.text()))
            .containsExactlyElementsOf(testCase.expectedLines());
    }

    private record CleanTextCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<CleanTextCase> cleanTextCases() {
        return Stream.of(
            new CleanTextCase("white space at both ends is removed", " \t\u3000one\n ", "one"),
            new CleanTextCase("a character that a file cannot hold is removed", "\uFFFE o\u0001ne", "one"),
            new CleanTextCase("text of only white space becomes empty", " \t\n\u3000", ""),
            new CleanTextCase("text of only invisible characters becomes empty", "\u00A0\u200B\u00A0", ""),
            new CleanTextCase("a no-break space beside visible text stays", " \u00A0one\u00A0 ", "\u00A0one\u00A0"),
            new CleanTextCase("straight quotes and a run of spaces inside the text stay", "\"one\"   'two'", "\"one\"   'two'"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cleanTextCases")
    void testCleanTextKeepsOnlyStorableTextWithoutOuterWhiteSpaceAndIsIdempotent(CleanTextCase testCase) {
        var once = StringUtils.cleanText(testCase.raw());

        assertThat(once).isEqualTo(testCase.expected());
        assertThat(StringUtils.cleanText(once)).isEqualTo(once);
    }

    static Stream<ProcessTextCase> processTextCases() {
        return Stream.of(
            new ProcessTextCase(
                "the text is trimmed",
                "  Brahmă  ",
                "Brahmă",
                "Brahma"
            ),
            new ProcessTextCase(
                "a run of spaces between words collapses to one space",
                "ĂRATI   song",
                "ĂRATI song",
                "ARATI song"
            ),
            new ProcessTextCase(
                "a line break survives while the space runs on each line collapse",
                "Hă  one\nline  two",
                "Hă one\nline two",
                "Ha one\nline two"
            ),
            new ProcessTextCase(
                "quotes, double hyphens and runs of dots become typographic",
                "\"Hă\" -- it's ă...",
                "“Hă” — it’s ă…",
                "“Ha” — it’s a…"
            ),
            new ProcessTextCase(
                "the spaces around a character that a file cannot hold are trimmed and collapsed",
                "￾ Hă \u0001 one",
                "Hă one",
                "Ha one"
            ),
            new ProcessTextCase(
                "text of only whitespace becomes empty",
                "  \t  ",
                "",
                ""
            ),
            new ProcessTextCase(
                "an ideographic space at either end is trimmed",
                "　Hă　",
                "Hă",
                "Ha"
            ),
            new ProcessTextCase(
                "text of only an ideographic space becomes empty",
                "　",
                "",
                ""
            ),
            new ProcessTextCase(
                "text of only invisible characters becomes empty",
                "\u00A0\u200B\u00A0",
                "",
                ""
            ),
            new ProcessTextCase(
                "a no-break space at the end of visible text stays",
                "Hă\u00A0 ",
                "Hă\u00A0",
                "Ha\u00A0"
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("processTextCases")
    void testProcessTextCleansTheTextAndAppliesTheShortARule(ProcessTextCase testCase) {
        for (var shortA : ShortA.values()) {
            assertThat(StringUtils.processText(testCase.raw(), shortA))
                .as(shortA.name())
                .isEqualTo(testCase.expectedUnder(shortA));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("processTextCases")
    void testProcessTextIsIdempotentUnderEachShortARule(ProcessTextCase testCase) {
        for (var shortA : ShortA.values()) {
            var once = StringUtils.processText(testCase.raw(), shortA);

            assertThat(StringUtils.processText(once, shortA)).as(shortA.name()).isEqualTo(once);
        }
    }
}
