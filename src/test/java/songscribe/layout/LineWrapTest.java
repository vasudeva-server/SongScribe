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

package songscribe.layout;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Ss;
import songscribe.dom.TextRule;

import static org.assertj.core.api.Assertions.assertThat;

class LineWrapTest extends UnitTest {

    /**
     * Not whole, so that a wrap that rounds a width can choose another split. Every width is a whole
     * number of sixteenths, which a double holds exactly, so equal costs compare as equal.
     */
    private static final double CHARACTER_WIDTH_SS = 1.25;

    /** How much narrower a letter and the space after it are together than apart. */
    private static final double KERN_SS = 0.0625;

    private static final Pattern KERNED_PAIR_PATTERN = Pattern.compile("[a-z] ");

    private static final int COLUMNS_WIDER_THAN_EACH_LINE = 20;

    private static final int SEARCHED_WORD_COUNT = 6;
    private static final List<Integer> SEARCHED_WORD_LENGTHS = List.of(1, 3, 4, 7);
    private static final char FIRST_WORD_LETTER = 'a';

    /**
     * The kerning of a whole line stays far below the width of one character, so a line fits a width
     * of {@code n} columns exactly when it has at most {@code n} characters, and each case's
     * expected split can be read off the text. A real font would make the same cases depend on
     * which faces the machine running the suite happens to have.
     */
    private static double widthSs(String line) {
        var kernedPairCount = KERNED_PAIR_PATTERN.matcher(line).results().count();

        return line.length() * CHARACTER_WIDTH_SS - kernedPairCount * KERN_SS;
    }

    private static double maxWidthSs(int columns) {
        return columns * CHARACTER_WIDTH_SS;
    }

    private static List<String> balancedWrap(String text, int maxWidthColumns) {
        return LineWrap.balanced(
            text, line -> new Ss(widthSs(line)), new Ss(maxWidthSs(maxWidthColumns)));
    }

    private static List<String> greedyWrap(String text, int maxWidthColumns) {
        return LineWrap.greedy(
            text, line -> new Ss(widthSs(line)), new Ss(maxWidthSs(maxWidthColumns)));
    }

    private static IntStream searchedWidthColumns() {
        return IntStream.of(3, 5, 8, 12);
    }

    /**
     * @param maxWidthColumns the width to wrap at, in characters, so a row reads against
     *                        its own text rather than against a width in staff spaces
     */
    private record WrapCase(
        String description,
        String text,
        int maxWidthColumns,
        List<String> expectedLines
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("balancedCases")
    void testWordsAndLineBreaksSeparateTheTextAndAPartWithNoWordsGivesNoLine(WrapCase testCase) {
        assertThat(balancedWrap(testCase.text(), testCase.maxWidthColumns()))
            .containsExactlyElementsOf(testCase.expectedLines());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("greedyCases")
    void testGreedyWrapKeepsEachTypedLineAndWhatStartsItAndTreatsWhiteSpaceInAndAfterIt(WrapCase testCase) {
        assertThat(greedyWrap(testCase.text(), testCase.maxWidthColumns()))
            .containsExactlyElementsOf(testCase.expectedLines());
    }

    @Test
    void testGreedyWrapGivesATypedLineWithNoVisibleTextOneLineWithNone() {
        var lines = greedyWrap("one\n \u00A0 \ntwo", COLUMNS_WIDER_THAN_EACH_LINE);

        assertThat(lines).hasSize(3);
        assertThat(lines.getFirst()).isEqualTo("one");
        assertThat(TextRule.hasVisibleText(lines.get(1))).isFalse();
        assertThat(lines.getLast()).isEqualTo("two");
    }

    /** Over every text of {@link #searchedTexts}. */
    @ParameterizedTest
    @MethodSource("searchedWidthColumns")
    void testGreedyWrapKeepsTheWordsInOrderAndFillsEachLine(int maxWidthColumns) {
        var maxWidthSs = maxWidthSs(maxWidthColumns);

        for (var words : searchedTexts()) {
            var text = String.join(" ", words);
            var wrapped = greedyWrap(text, maxWidthColumns);

            assertThat(String.join(" ", wrapped)).isEqualTo(text);
            assertThat(wrapped).allMatch(line -> fits(line, maxWidthSs), "fits or is a single word");

            for (var i = 1; i < wrapped.size(); i++) {
                var firstWordOfNextLine = wrapped.get(i).split(" ")[0];

                assertThat(widthSs(wrapped.get(i - 1) + " " + firstWordOfNextLine))
                    .as("room in line %d of %s", i - 1, wrapped)
                    .isGreaterThan(maxWidthSs);
            }
        }
    }

    /**
     * Tries every way of cutting a text into lines, over every text of up to
     * {@link #SEARCHED_WORD_COUNT} words of {@link #SEARCHED_WORD_LENGTHS}.
     */
    @ParameterizedTest
    @MethodSource("searchedWidthColumns")
    void testBalancedWrapKeepsTheWordsInOrderAndNoOtherSplitIsShorterOrBetterBalanced(int maxWidthColumns) {
        var maxWidthSs = maxWidthSs(maxWidthColumns);

        for (var words : searchedTexts()) {
            var best = splitsOf(words).stream()
                .filter(split -> split.stream().allMatch(line -> fits(line, maxWidthSs)))
                .min(Comparator.<List<String>>comparingInt(List::size)
                    .thenComparingDouble(split -> unusedSquares(split, maxWidthSs))
                    .thenComparingDouble(split -> -widthSs(split.getFirst())))
                .orElseThrow();
            var text = String.join(" ", words);
            var wrapped = balancedWrap(text, maxWidthColumns);

            assertThat(String.join(" ", wrapped)).isEqualTo(text);
            assertThat(wrapped).allMatch(line -> fits(line, maxWidthSs), "fits or is a single word");
            assertThat(wrapped.size()).as("lines of %s", wrapped).isEqualTo(best.size());
            assertThat(unusedSquares(wrapped, maxWidthSs)).as("balance of %s", wrapped)
                .isEqualTo(unusedSquares(best, maxWidthSs));
            assertThat(widthSs(wrapped.getFirst())).as("first line of %s", wrapped)
                .isEqualTo(widthSs(best.getFirst()));
        }
    }

    /**
     * @param costAboveLeast how much more the split with the longer first line costs than the other,
     *                       as a multiple of the tolerance
     */
    private record NearlyEqualCase(String description, double costAboveLeast, List<String> expectedLines) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NearlyEqualCase> nearlyEqualCases() {
        return Stream.of(
            new NearlyEqualCase(
                "a cost within the tolerance is equal, so the longer first line wins",
                0.5,
                List.of("a b", "c")
            ),
            new NearlyEqualCase(
                "a cost past the tolerance is not equal, so the least cost wins",
                2,
                List.of("a", "b c")
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nearlyEqualCases")
    void testSplitsAreEquallyBalancedUpToTheTolerance(NearlyEqualCase testCase) {
        var maxWidthSs = 3.0;
        var singleWordWidthSs = 1.0;
        var fullTextWidthSs = 4.0;

        // The single word costs the same in both splits, and "b c" leaves 1 unused, which costs 1. So
        // the splits differ by what "a b" costs above 1.
        var pairWidthSs = 2.0;
        var extraCost = testCase.costAboveLeast() * LineWrap.EQUAL_BALANCE_TOLERANCE;
        var firstPairWidthSs = maxWidthSs - Math.sqrt(1 + extraCost);

        var lines = LineWrap.balanced(
            "a b c",
            line -> new Ss(switch (line) {
                case "a b" -> firstPairWidthSs;
                case "b c" -> pairWidthSs;
                case "a b c" -> fullTextWidthSs;
                default -> singleWordWidthSs;
            }),
            new Ss(maxWidthSs));

        assertThat(lines).isEqualTo(testCase.expectedLines());
    }

    private static List<List<String>> searchedTexts() {
        var texts = new ArrayList<List<String>>();
        List<List<String>> shorter = List.of(List.of());

        for (var count = 1; count <= SEARCHED_WORD_COUNT; count++) {
            var letter = String.valueOf((char) (FIRST_WORD_LETTER + count - 1));
            shorter = shorter.stream()
                .flatMap(text -> SEARCHED_WORD_LENGTHS.stream().map(length -> {
                    var longer = new ArrayList<>(text);
                    longer.add(letter.repeat(length));
                    return List.<String>copyOf(longer);
                }))
                .toList();
            texts.addAll(shorter);
        }

        return texts;
    }

    private static List<List<String>> splitsOf(List<String> words) {
        if (words.isEmpty()) {
            return List.of(List.of());
        }

        var splits = new ArrayList<List<String>>();

        for (var end = 1; end <= words.size(); end++) {
            var firstLine = String.join(" ", words.subList(0, end));

            for (var rest : splitsOf(words.subList(end, words.size()))) {
                var split = new ArrayList<String>();
                split.add(firstLine);
                split.addAll(rest);
                splits.add(split);
            }
        }

        return splits;
    }

    private static boolean fits(String line, double maxWidthSs) {
        return !line.contains(" ") || widthSs(line) <= maxWidthSs;
    }

    private static double unusedSquares(List<String> split, double maxWidthSs) {
        return split.stream()
            .mapToDouble(line -> Math.max(0, maxWidthSs - widthSs(line)))
            .map(unused -> unused * unused)
            .sum();
    }

    static Stream<WrapCase> greedyCases() {
        return Stream.of(
            new WrapCase("two typed lines that both fit", "one two\nthree", 20, List.of("one two", "three")),
            new WrapCase(
                "a typed line that wraps before one that does not",
                "aaa bbb ccc\ndd ee",
                7,
                List.of("aaa bbb", "ccc", "dd ee")
            ),
            new WrapCase("a blank line between two typed lines", "one\n\ntwo", 20, List.of("one", "", "two")),
            new WrapCase(
                "an indent on a typed line that wraps", "  aaa bbb ccc", 9, List.of("  aaa bbb", "ccc")),
            new WrapCase(
                "white space at the end of a typed line is in no line", "one  \ntwo", 20, List.of("one", "two")),
            new WrapCase("a line feed at the end of the text gives an empty line", "one\n", 20, List.of("one", "")),
            new WrapCase("a gap of only ASCII white space is one space", "one\ttwo", 20, List.of("one two")),
            new WrapCase(
                "a gap of other white space inside a line is as typed",
                "aaa\u3000bbb",
                20,
                List.of("aaa\u3000bbb")
            ),
            new WrapCase(
                "the gap at which a line breaks is in neither line", "aaa\u3000bbb", 5, List.of("aaa", "bbb")),
            new WrapCase(
                "a no-break space holds two words together",
                "aa bbbb\u00A0cc",
                8,
                List.of("aa", "bbbb\u00A0cc")
            ),
            new WrapCase(
                // "by Sri" and "Chinmoy’s song" would fit.
                "the name of Sri Chinmoy stays on one line",
                "by Sri Chinmoy’s song",
                14,
                List.of("by", "Sri\u00A0Chinmoy’s", "song")
            )
        );
    }

    static Stream<WrapCase> balancedCases() {
        return Stream.of(
            new WrapCase(
                "a no-break space holds two words together",
                "aaaa\u00A0bbbb cc",
                5,
                List.of("aaaa\u00A0bbbb", "cc")
            ),
            new WrapCase(
                // "Songs of Sri" and "Chinmoy" would be better balanced.
                "the name of Sri Chinmoy stays on one line",
                "Songs of Sri Chinmoy",
                14,
                List.of("Songs of", "Sri\u00A0Chinmoy")
            ),
            new WrapCase(
                "a wide space inside a line is drawn as typed",
                "aaa\u3000bbb",
                20,
                List.of("aaa\u3000bbb")
            ),
            new WrapCase(
                "a line breaks at a wide space, which is in neither line",
                "aaa\u3000bbb",
                5,
                List.of("aaa", "bbb")
            ),
            new WrapCase(
                "a wide space between two ordinary spaces is drawn as typed with both of them",
                "aaa \u2003 bbb",
                20,
                List.of("aaa \u2003 bbb")
            ),
            new WrapCase(
                "a wide space between two ordinary spaces gets no line of its own",
                "aaa \u2003 bbb",
                5,
                List.of("aaa", "bbb")
            ),
            new WrapCase(
                // The two words and one space would fit in this width.
                "a wide gap counts with its full width",
                "aaa\u3000\u3000\u3000bbb",
                8,
                List.of("aaa", "bbb")
            ),
            new WrapCase(
                "a zero-width space that stands alone is not a word",
                "aaa \u200B bbb",
                5,
                List.of("aaa", "bbb")
            ),
            new WrapCase(
                "a no-break space that stands alone is not a word",
                "aaa \u00A0 bbb",
                5,
                List.of("aaa", "bbb")
            ),
            new WrapCase(
                "text of only a no-break space yields no line",
                "\u00A0",
                20,
                List.of()
            ),
            new WrapCase(
                "what stands before the first word is kept as typed",
                "\u00A0 word",
                20,
                List.of("\u00A0 word")
            ),
            new WrapCase(
                "a carriage return is white space and ends no line",
                "one\rtwo",
                20,
                List.of("one two")
            ),
            new WrapCase(
                "a repeated word survives on both lines",
                "the sun and the moon",
                12,
                List.of("the sun and", "the moon")
            ),
            new WrapCase(
                "whitespace runs collapse and the text is stripped",
                "  the \t quick  ",
                20,
                List.of("the quick")
            ),
            new WrapCase(
                "text of nothing but whitespace yields no line",
                "   ",
                20,
                List.of()
            ),
            new WrapCase("empty text yields no line", "", 20, List.of()),
            new WrapCase(
                "white space outside ASCII alone yields no line",
                "\u3000",
                20,
                List.of()
            ),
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
                "text of nothing but breaks yields no line",
                "\n \n",
                20,
                List.of()
            )
        );
    }
}
