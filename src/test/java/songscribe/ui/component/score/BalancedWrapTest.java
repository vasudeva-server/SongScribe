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

package songscribe.ui.component.score;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.ViewPx;

import static org.assertj.core.api.Assertions.assertThat;

class BalancedWrapTest extends UnitTest {

    /** Not whole, so that the rounded widths of the parts of a line do not add up to its own. */
    private static final double CHARACTER_WIDTH_VIEW_PX = 10.25;

    /** How much narrower a letter and the space after it are together than apart. */
    private static final double KERN_VIEW_PX = 0.5;

    private static final Pattern KERNED_PAIR_PATTERN = Pattern.compile("[a-z] ");

    private static final int SEARCHED_WORD_COUNT = 6;
    private static final List<Integer> SEARCHED_WORD_LENGTHS = List.of(1, 3, 4, 7);
    private static final char FIRST_WORD_LETTER = 'a';

    /**
     * The kerning of a whole line stays far below the width of one character, so a line fits a width
     * of {@code n} columns exactly when it has at most {@code n} characters, and each case's
     * expected split can be read off the text. A real font would make the same cases depend on
     * which faces the machine running the suite happens to have.
     */
    private static int widthViewPx(String line) {
        var kernedPairCount = KERNED_PAIR_PATTERN.matcher(line).results().count();

        return (int) Math.ceil(line.length() * CHARACTER_WIDTH_VIEW_PX - kernedPairCount * KERN_VIEW_PX);
    }

    private static int maxWidthViewPx(int columns) {
        return (int) Math.ceil(columns * CHARACTER_WIDTH_VIEW_PX);
    }

    private static List<String> wrap(String text, int maxWidthColumns) {
        return BalancedWrap.wrap(
            text, line -> new ViewPx(widthViewPx(line)), new ViewPx(maxWidthViewPx(maxWidthColumns)));
    }

    /**
     * @param maxWidthColumns the width to wrap at, in characters, so a row reads against
     *                        its own text rather than against a pixel count
     */
    private record WrapCase(
        String description,
        String text,
        int maxWidthColumns,
        List<String> expectedLines
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("wrapCases")
    void testWordsAndLineBreaksSeparateTheTextAndAPartWithNoWordsGivesNoLine(WrapCase testCase) {
        assertThat(wrap(testCase.text(), testCase.maxWidthColumns()))
            .containsExactlyElementsOf(testCase.expectedLines());
    }

    /**
     * Tries every way of cutting a text into lines, over every text of up to
     * {@link #SEARCHED_WORD_COUNT} words of {@link #SEARCHED_WORD_LENGTHS}.
     */
    @ParameterizedTest
    @ValueSource(ints = {3, 5, 8, 12})
    void testWrapKeepsTheWordsInOrderAndNoOtherSplitIsShorterOrBetterBalanced(int maxWidthColumns) {
        var maxWidthViewPx = maxWidthViewPx(maxWidthColumns);

        for (var words : searchedTexts()) {
            var best = splitsOf(words).stream()
                .filter(split -> split.stream().allMatch(line -> fits(line, maxWidthViewPx)))
                .min(Comparator.<List<String>>comparingInt(List::size)
                    .thenComparingInt(split -> unusedSquares(split, maxWidthViewPx))
                    .thenComparingInt(split -> -widthViewPx(split.getFirst())))
                .orElseThrow();
            var text = String.join(" ", words);
            var wrapped = wrap(text, maxWidthColumns);

            assertThat(String.join(" ", wrapped)).isEqualTo(text);
            assertThat(wrapped).allMatch(line -> fits(line, maxWidthViewPx), "fits or is a single word");
            assertThat(wrapped.size()).as("lines of %s", wrapped).isEqualTo(best.size());
            assertThat(unusedSquares(wrapped, maxWidthViewPx)).as("balance of %s", wrapped)
                .isEqualTo(unusedSquares(best, maxWidthViewPx));
            assertThat(widthViewPx(wrapped.getFirst())).as("first line of %s", wrapped)
                .isEqualTo(widthViewPx(best.getFirst()));
        }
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

    private static boolean fits(String line, int maxWidthViewPx) {
        return !line.contains(" ") || widthViewPx(line) <= maxWidthViewPx;
    }

    private static int unusedSquares(List<String> split, int maxWidthViewPx) {
        return split.stream()
            .mapToInt(line -> Math.max(0, maxWidthViewPx - widthViewPx(line)))
            .map(unused -> unused * unused)
            .sum();
    }

    static Stream<WrapCase> wrapCases() {
        return Stream.of(
            new WrapCase(
                "a no-break space holds two words together",
                "aaaa\u00A0bbbb cc",
                5,
                List.of("aaaa\u00A0bbbb", "cc")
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
