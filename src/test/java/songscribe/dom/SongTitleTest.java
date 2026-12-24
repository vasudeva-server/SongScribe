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
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class SongTitleTest extends UnitTest {

    private static final String LINE_FEED = "\n";
    private static final String CARRIAGE_RETURN = "\r";
    private static final String CRLF = "\r\n";

    /** A raw title and what {@link SongTitle#cleanedText} promises to make of it. */
    private record TitleCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * Titles written with line feeds only. The line-ending cases below derive their
     * carriage-return variants from these, so a case added here is covered by both.
     */
    static Stream<TitleCase> titleCases() {
        return Stream.of(
            new TitleCase(
                "the first break is kept and every later one becomes a space",
                "One\nTwo\nThree\nFour",
                "One\nTwo Three Four"
            ),
            new TitleCase(
                "a blank line between two lines is dropped",
                "One\n\nTwo",
                "One\nTwo"
            ),
            new TitleCase(
                "a blank first line is dropped rather than spending the title's one break",
                "\nOne\nTwo",
                "One\nTwo"
            ),
            new TitleCase(
                "a trailing break leaves no empty second line",
                "One\n",
                "One"
            ),
            new TitleCase(
                "each line is trimmed and its space runs collapsed",
                "  One   word  \n  Two   words  ",
                "One word\nTwo words"
            ),
            new TitleCase(
                "a title of nothing but whitespace and breaks is empty",
                "  \n \t \n  ",
                ""
            ),
            new TitleCase(
                "a title of nothing but invisible characters is empty",
                "\u00A0\n\u200B",
                ""
            ),
            new TitleCase(
                "a line of a no-break space is dropped rather than spending the title's one break",
                "\u00A0\nOne\nTwo",
                "One\nTwo"
            ),
            new TitleCase(
                "a title with no break is left on one line",
                "One  word",
                "One word"
            ),
            new TitleCase("a short A becomes a plain a", "Brahmă", "Brahma"),
            new TitleCase(
                "quotes, dashes and dots become typographic", "\"Name\" -- it's ...", "“Name” — it’s …")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("titleCases")
    void testTheCleanedTextKeepsTheFirstBreakAndCleansEachLine(TitleCase testCase) {
        assertThat(SongTitle.cleanedText(testCase.raw())).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("titleCases")
    void testCleaningACleanedTextGivesThatText(TitleCase testCase) {
        var once = SongTitle.cleanedText(testCase.raw());

        assertThat(SongTitle.cleanedText(once)).isEqualTo(once);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("titleCases")
    void testTheCleanedTextReadsEveryLineEndingTheSameWay(TitleCase testCase) {
        var raw = testCase.raw();

        assertThat(SongTitle.cleanedText(raw.replace(LINE_FEED, CRLF))).isEqualTo(testCase.expected());
        assertThat(SongTitle.cleanedText(raw.replace(LINE_FEED, CARRIAGE_RETURN))).isEqualTo(testCase.expected());
    }

    @Test
    void testATitleHoldsTheCleanedText() {
        var raw = "  Brahmă  \n\n\"Two\"\nThree";

        assertThat(new SongTitle(raw).text()).isEqualTo(SongTitle.cleanedText(raw));
    }

    /** The words of some lyrics and the title that their first {@code maxWords} words give. */
    private record LyricTitleCase(String description, List<String> words, int maxWords, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricTitleCase> lyricTitleCases() {
        return Stream.of(
            new LyricTitleCase("fewer words than the limit are all taken",
                List.of("my", "love"), 3, "my Love"),
            new LyricTitleCase("words past the limit are left out",
                List.of("my", "love", "is", "free"), 3, "my Love Is"),
            new LyricTitleCase("one word keeps its first letter as it is",
                List.of("love"), 3, "love"),
            new LyricTitleCase("a compound counts as one word and its later part starts with a capital",
                List.of("self-giving", "love", "wins"), 2, "self-Giving Love"),
            new LyricTitleCase("a word in quotation marks starts with a capital",
                List.of("say", "“love”"), 2, "say “Love”"),
            new LyricTitleCase("a mark inside the title stays",
                List.of("love,", "my", "love"), 3, "love, My Love"),
            new LyricTitleCase("a mark before the words past the limit is dropped",
                List.of("my", "love,", "my", "light"), 2, "my Love"),
            new LyricTitleCase("no words give an empty title",
                List.of(), 3, ""),
            new LyricTitleCase("a word of dropped marks only gives an empty title",
                List.of("…"), 3, "")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricTitleCases")
    void testTextFromLyricWordsJoinsTheFirstWords(LyricTitleCase testCase) {
        assertThat(titleOf(testCase.words(), testCase.maxWords())).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "\"{0}\" is dropped")
    @ValueSource(strings = {",", ";", ":", "-", "–", "—", ".", "…", "...", ",—"})
    void testTextFromLyricWordsDropsAMarkThatClosesTheLastWord(String mark) {
        assertThat(titleOf(List.of("my", "love" + mark), 2)).isEqualTo("my Love");
    }

    @ParameterizedTest(name = "\"{0}\" stays")
    @ValueSource(strings = {"e", "é", "é", "7", "?", "!", "”", "’", ")", "]", ".”"})
    void testTextFromLyricWordsKeepsAnyOtherEndOfTheLastWord(String end) {
        assertThat(titleOf(List.of("my", "Lov" + end), 2)).isEqualTo("my Lov" + end);
    }

    /** A song number and the text that {@link SongTitle#numbered} promises for it. */
    private record NumberedCase(String description, SongNumber number, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NumberedCase> numberedCases() {
        return Stream.of(
            new NumberedCase("a song with no number is its title alone",
                SongNumber.NoNumber.INSTANCE, "Aspiration"),
            new NumberedCase("a number comes before the title, after a period and a space",
                new SongNumber.Numbered(12), "12. Aspiration")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberedCases")
    void testNumberedHasTheFormOfTheNumberAndTheTitle(NumberedCase testCase) {
        assertThat(new SongTitle("Aspiration").numbered(testCase.number())).isEqualTo(testCase.expected());
    }

    private static String titleOf(List<String> words, int maxWords) {
        return SongTitle.textFromLyricWords(words, maxWords);
    }
}
