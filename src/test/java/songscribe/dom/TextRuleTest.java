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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class TextRuleTest extends UnitTest {

    private static final List<TextRule> TYPOGRAPHIC_RULES =
        List.of(TextRule.TYPOGRAPHIC, TextRule.TYPOGRAPHIC_PLAIN_A);

    /**
     * @param kept     what {@code raw} cleans to under {@link TextRule#TYPOGRAPHIC}
     * @param stripped what {@code raw} cleans to under {@link TextRule#TYPOGRAPHIC_PLAIN_A}
     */
    private record ProcessTextCase(String description, String raw, String kept, String stripped) {

        String expectedUnder(TextRule rule) {
            return rule == TextRule.TYPOGRAPHIC ? kept : stripped;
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
            "\t", "\n", " ","퟿", "", "�", "𐀀", "􏿿");
        var unstorable = List.of(
            "\0", "\b", "\u000E", "\u001F", "\uD800", "\uDFFF", "￾", "￿");

        assertThat(storable).allSatisfy(character ->
            assertThat(TextRule.PLAIN.clean("a" + character + "b")).isEqualTo("a" + character + "b"));
        assertThat(unstorable).allSatisfy(character ->
            assertThat(TextRule.PLAIN.clean("a" + character + "b")).isEqualTo("ab"));
    }

    @Test
    void testEachLineBreakOfATextBecomesALineFeed() {
        var lineBreaks = List.of("\r\n", "\r", "\u000B", "\f", "\u0085", "\u2028", "\u2029");

        assertThat(lineBreaks).allSatisfy(lineBreak ->
            assertThat(TextRule.PLAIN.clean("a" + lineBreak + "b")).isEqualTo("a\nb"));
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
        assertThat(TextRule.hasVisibleText(testCase.text())).isEqualTo(testCase.visible());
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
        assertThat(TextRule.visibleLines(testCase.text()))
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
        var once = TextRule.PLAIN.clean(testCase.raw());

        assertThat(once).isEqualTo(testCase.expected());
        assertThat(TextRule.PLAIN.clean(once)).isEqualTo(once);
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
    void testATypographicRuleCleansTheTextAndAppliesItsShortARule(ProcessTextCase testCase) {
        for (var rule : TYPOGRAPHIC_RULES) {
            assertThat(rule.clean(testCase.raw()))
                .as(rule.name())
                .isEqualTo(testCase.expectedUnder(rule));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("processTextCases")
    void testATypographicRuleIsIdempotent(ProcessTextCase testCase) {
        for (var rule : TYPOGRAPHIC_RULES) {
            var once = rule.clean(testCase.raw());

            assertThat(rule.clean(once)).as(rule.name()).isEqualTo(once);
        }
    }
}
