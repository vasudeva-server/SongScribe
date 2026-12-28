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

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class TextRuleTest extends UnitTest {

    static final List<String> LINE_BREAKS =
        List.of("\n", "\r\n", "\r", "\u000B", "\f", "\u0085", "\u2028", "\u2029");

    /**
     * @param kept     what {@code raw} cleans to under {@link TextRule#TYPOGRAPHIC}
     * @param stripped what {@code raw} cleans to under {@link TextRule#TYPOGRAPHIC_PLAIN_A}
     */
    private record TypographicCase(String description, String raw, String kept, String stripped) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One character at each end of each range of the Char production, and one outside each end. */
    @Test
    void testOnlyTheCharactersThatAnXmlDocumentCannotHoldAreRemoved() {
        var storable = List.of(
            "\t", "\n", " ","\uD7FF", "\uE000", "\uFFFD", "\uD800\uDC00", "\uDBFF\uDFFF");
        var unstorable = List.of(
            "\0", "\b", "\u000E", "\u001F", "\uD800", "\uDFFF", "\uFFFE", "\uFFFF");

        assertThat(storable).allSatisfy(character ->
            assertThat(TextRule.PLAIN.clean("a" + character + "b")).isEqualTo("a" + character + "b"));
        assertThat(unstorable).allSatisfy(character ->
            assertThat(TextRule.PLAIN.clean("a" + character + "b")).isEqualTo("ab"));
    }

    @Test
    void testEachLineBreakOfATextIsHeldAndBecomesALineFeed() {
        assertThat(LINE_BREAKS).allSatisfy(lineBreak -> {
            var text = "a" + lineBreak + "b";

            assertThat(TextRule.holdsLineBreak(text)).isTrue();
            assertThat(TextRule.PLAIN.clean(text)).isEqualTo("a\nb");
            assertThat(TextRule.visibleLines(text)).containsExactly("a", "b");
        });
    }

    @Test
    void testATextWithNoLineBreakHoldsNone() {
        assertThat(TextRule.holdsLineBreak("a \t b")).isFalse();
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
    void testCleanTextKeepsOnlyStorableTextWithoutOuterWhiteSpace(CleanTextCase testCase) {
        assertThat(TextRule.PLAIN.clean(testCase.raw())).isEqualTo(testCase.expected());
    }

    private static Stream<CleanTextCase> cleanEachLineCases() {
        return Stream.of(
            new CleanTextCase("spaces in front of a second line go", "one\n  two", "one\ntwo"),
            new CleanTextCase("spaces at the end of a first line go", "one  \ntwo", "one\ntwo"),
            new CleanTextCase("a blank line in the middle goes", "one\n\ntwo", "one\ntwo"),
            new CleanTextCase("a line of only a no-break space goes", "one\n\u00A0\ntwo", "one\ntwo"),
            new CleanTextCase("a text with nothing visible becomes empty", " \n\u00A0\n\u200B", ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cleanEachLineCases")
    void testCleaningEachLineKeepsOnlyVisibleLinesWithoutOuterWhiteSpace(CleanTextCase testCase) {
        assertThat(TextRule.values()).allSatisfy(rule ->
            assertThat(rule.cleanEachLine(testCase.raw())).isEqualTo(testCase.expected()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cleanEachLineCases")
    void testCleaningEachLineOfACleanedTextChangesNothing(CleanTextCase testCase) {
        assertThat(TextRule.values()).allSatisfy(rule -> {
            var once = rule.cleanEachLine(testCase.raw());

            assertThat(rule.cleanEachLine(once)).isEqualTo(once);
        });
    }

    private static Stream<TypographicCase> typographicCases() {
        return Stream.of(
            new TypographicCase("the text is trimmed", "  Brahmă  ", "Brahmă", "Brahma"),
            new TypographicCase(
                "a run of spaces between words collapses to one space",
                "ĂRATI   song", "ĂRATI song", "ARATI song"),
            new TypographicCase(
                "a line break survives while the space runs on each line collapse",
                "Hă  one\nline  two", "Hă one\nline two", "Ha one\nline two"),
            new TypographicCase(
                "quotes, double hyphens and runs of dots become typographic",
                "\"Hă\" -- it's ă...", "“Hă” — it’s ă…", "“Ha” — it’s a…"),
            new TypographicCase(
                "the spaces around a character that a file cannot hold are trimmed and collapsed",
                "\uFFFE Hă \u0001 one", "Hă one", "Ha one"),
            new TypographicCase("text of only whitespace becomes empty", "  \t  ", "", ""),
            new TypographicCase("an ideographic space at either end is trimmed", "\u3000Hă\u3000", "Hă", "Ha"),
            new TypographicCase("text of only an ideographic space becomes empty", "\u3000", "", ""),
            new TypographicCase("text of only invisible characters becomes empty", "\u00A0\u200B\u00A0", "", ""),
            new TypographicCase(
                "a no-break space at the end of visible text stays", "Hă\u00A0 ", "Hă\u00A0", "Ha\u00A0"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("typographicCases")
    void testATypographicRuleCleansTheTextAndAppliesItsShortARule(TypographicCase testCase) {
        assertThat(TextRule.TYPOGRAPHIC.clean(testCase.raw())).isEqualTo(testCase.kept());
        assertThat(TextRule.TYPOGRAPHIC_PLAIN_A.clean(testCase.raw())).isEqualTo(testCase.stripped());
    }

    private static Stream<CleanTextCase> punctuationCases() {
        return Stream.of(
            new CleanTextCase("quotes around a word open and close", "say 'om' \"om\"", "say ‘om’ “om”"),
            new CleanTextCase("an apostrophe inside a word closes", "I've we'll the Lord's", "I’ve we’ll the Lord’s"),
            new CleanTextCase("an apostrophe at the end of a word closes", "the singers' song", "the singers’ song"),
            new CleanTextCase("a quote after a line break opens", "a\n\"b\"", "a\n“b”"),
            new CleanTextCase("a quote after an opening bracket opens", "(\"a\") ['b'] {\"c\"}", "(“a”) [‘b’] {“c”}"),
            new CleanTextCase("a single quote inside double quotes opens", "\"'a' b\"", "“‘a’ b”"),
            new CleanTextCase("a double quote inside single quotes opens", "'\"a\" b'", "‘“a” b’"),
            new CleanTextCase("quotes beside punctuation close", "\"a\", 'b'.", "“a”, ‘b’."),
            new CleanTextCase("a quote between a dash and a word opens", "a--\"b\" c—'d'", "a—“b” c—‘d’"),
            new CleanTextCase("a quote after a dash that ends a phrase closes", "\"I was--\"", "“I was—”"),
            new CleanTextCase(
                "a quote between a dash and a space closes", "\"I was--\" he said", "“I was—” he said"),
            new CleanTextCase("a quote between an en dash and a word opens", "1931–\"om\"", "1931–“om”"),
            new CleanTextCase("a quote after an en dash that ends a phrase closes", "\"I was–\"", "“I was–”"),
            new CleanTextCase("a quote between a dash and a digit opens", "a--\"108\"", "a—“108”"),
            new CleanTextCase("an apostrophe after a single hyphen closes", "rock-'n'-roll", "rock-’n’-roll"),
            new CleanTextCase("a double quote between a hyphen and a word opens", "non-\"dual\"", "non-“dual”"),
            new CleanTextCase("a double quote after a hyphen that ends a phrase closes", "\"pre-\"", "“pre-”"),
            new CleanTextCase(
                "quotes between a hyphen and a word open from the double one", "x-\"'b'\"", "x-“‘b’”"),
            new CleanTextCase("quotes between a dash and a word both open", "a--\"'b' c\"", "a—“‘b’ c”"),
            new CleanTextCase("quotes after a dash that ends a phrase both close", "\"'I was--'\"", "“‘I was—’”"),
            new CleanTextCase("one hyphen and two dots stay", "self-giving..", "self-giving.."),
            new CleanTextCase("a longer run of hyphens or dots is one mark", "a---b....", "a—b…"),
            new CleanTextCase("spaces that start a line stay", "one\n  two  three", "one\n  two three"),
            new CleanTextCase(
                "spaces after an ideographic space that starts a line stay",
                "one\n\u3000  two", "one\n\u3000  two"),
            new CleanTextCase("a quote after a no-break space opens", "a\u00A0\"b\"", "a\u00A0\u201Cb\u201D"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("punctuationCases")
    void testATypographicRuleSetsQuotesDashesDotsAndSpaces(CleanTextCase testCase) {
        assertThat(TextRule.TYPOGRAPHIC.clean(testCase.raw())).isEqualTo(testCase.expected());
        assertThat(TextRule.TYPOGRAPHIC_PLAIN_A.clean(testCase.raw())).isEqualTo(testCase.expected());
    }

    private static Stream<CleanTextCase> shortACases() {
        return Stream.of("\u0103", "\u0102", "a\u0306", "A\u0306").flatMap(shortA -> {
            var plain = shortA.equals("\u0103") || shortA.startsWith("a") ? "a" : "A";
            var accented = shortA + '\u0301';

            return Stream.of(
                new CleanTextCase("short A " + Arrays.toString(shortA.chars().toArray()), shortA, plain),
                new CleanTextCase(
                    "short A with a further mark " + Arrays.toString(accented.chars().toArray()),
                    accented, accented));
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shortACases")
    void testOnlyAShortAWithNoFurtherMarkBecomesThePlainLetter(CleanTextCase testCase) {
        assertThat(TextRule.TYPOGRAPHIC_PLAIN_A.clean("x" + testCase.raw() + "y"))
            .isEqualTo("x" + testCase.expected() + "y");
        assertThat(TextRule.TYPOGRAPHIC.clean("x" + testCase.raw() + "y")).isEqualTo("x" + testCase.raw() + "y");
    }

    private record FirstWordCase(String description, String text, String expectedWord) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<FirstWordCase> firstWordCases() {
        return Stream.of(
            new FirstWordCase("spaces before two words", "  sri chinmoy", "sri"),
            new FirstWordCase("a no-break space before a word", "\u00A0sri chinmoy", "sri"),
            new FirstWordCase("punctuation after a word", "love, peace", "love"),
            // The vowel signs and the virama are combining marks, not letters.
            new FirstWordCase(
                "a Devanagari word",
                "\u0928\u092E\u0938\u094D\u0924\u0947 \u0926\u0941\u0928\u093F\u092F\u093E",
                "\u0928\u092E\u0938\u094D\u0924\u0947"),
            new FirstWordCase(
                "a zero-width joiner inside a Bengali word",
                "\u09B0\u200D\u09CD\u09AF\u09BE\u09AC \u0995",
                "\u09B0\u200D\u09CD\u09AF\u09BE\u09AC"),
            new FirstWordCase(
                "a zero-width non-joiner inside a Devanagari word",
                "\u0915\u094D\u200C\u0937 \u0915",
                "\u0915\u094D\u200C\u0937"),
            new FirstWordCase(
                "a zero-width joiner at the end of a word",
                "\u09B9\u09A0\u09BE\u09A4\u09CD\u200D \u0995",
                "\u09B9\u09A0\u09BE\u09A4\u09CD\u200D"),
            new FirstWordCase(
                "a zero-width non-joiner at the end of a word",
                "\u0915\u094D\u200C \u0915",
                "\u0915\u094D\u200C"),
            new FirstWordCase("a zero-width joiner before a word", "\u200D\u0995", ""),
            new FirstWordCase("a zero-width non-joiner before a word", "\u200C\u0915", ""),
            new FirstWordCase("empty text", "", ""),
            new FirstWordCase("white space alone", " \t\n", ""),
            new FirstWordCase("a digit before a word", "1st love", ""),
            new FirstWordCase("a combining mark before a word", "\u0301love", ""),
            new FirstWordCase("a straight apostrophe before a word", "'tis love", ""),
            new FirstWordCase("a curly apostrophe before a word", " \u2019tis love", ""),
            new FirstWordCase("a straight apostrophe inside a word", "don't cry", "don't"),
            new FirstWordCase("a curly apostrophe inside a word", "don\u2019t cry", "don\u2019t"),
            new FirstWordCase("an apostrophe after a combining mark", "e\u0301'a b", "e\u0301'a"),
            new FirstWordCase("two apostrophes inside a word", "I'd've gone", "I'd've"),
            new FirstWordCase("two apostrophes together", "don''t cry", "don"),
            new FirstWordCase("a straight apostrophe after a word", "singers' song", "singers"),
            new FirstWordCase("a curly apostrophe after a word", "singers\u2019 song", "singers"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstWordCases")
    void testTheFirstWordIsTheLettersAndInnerApostrophesThatATextStartsWith(FirstWordCase testCase) {
        assertThat(TextRule.firstWord(testCase.text())).isEqualTo(testCase.expectedWord());
    }

    private static Stream<String> rawTexts() {
        return Stream.of(
                cleanTextCases().map(CleanTextCase::raw),
                punctuationCases().map(CleanTextCase::raw),
                shortACases().map(CleanTextCase::raw),
                typographicCases().map(TypographicCase::raw))
            .flatMap(raws -> raws);
    }

    @ParameterizedTest
    @MethodSource("rawTexts")
    void testCleaningACleanedTextChangesNothing(String raw) {
        assertThat(TextRule.values()).allSatisfy(rule -> {
            var once = rule.clean(raw);

            assertThat(rule.clean(once)).isEqualTo(once);
        });
    }
}
