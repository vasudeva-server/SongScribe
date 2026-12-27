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

import java.awt.Font;
import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.ViewPx;

import static org.assertj.core.api.Assertions.assertThat;

class BalancedWrapTest extends UnitTest {

    private static final int CHARACTER_WIDTH_VIEW_PX = 10;
    private static final int FONT_SIZE = 12;
    private static final int SEARCHED_WORD_COUNT = 6;
    private static final List<Integer> SEARCHED_WORD_LENGTHS = List.of(1, 3, 4, 7);
    private static final char FIRST_WORD_LETTER = 'a';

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
            return BalancedWrap.wrap(
                text,
                FIXED_WIDTH_METRICS,
                new ViewPx(maxWidthColumns * CHARACTER_WIDTH_VIEW_PX)
            );
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wrapCases")
    void testWrapSplitsTextIntoBalancedLines(WrapCase testCase) {
        assertThat(testCase.wrap()).containsExactlyElementsOf(testCase.expectedLines());
    }

    /**
     * Tries every way of cutting a text into lines, over every text of up to
     * {@link #SEARCHED_WORD_COUNT} words of {@link #SEARCHED_WORD_LENGTHS}.
     */
    @ParameterizedTest
    @ValueSource(ints = {3, 5, 8, 12})
    void testWrapKeepsTheWordsInOrderAndNoOtherSplitIsShorterOrBetterBalanced(int maxWidthColumns) {
        for (var words : searchedTexts()) {
            var best = splitsOf(words).stream()
                .filter(split -> split.stream().allMatch(
                    line -> line.size() == 1 || columns(line) <= maxWidthColumns))
                .min(Comparator.<List<List<String>>>comparingInt(List::size)
                    .thenComparingInt(split -> unusedSquares(split, maxWidthColumns))
                    .thenComparingInt(split -> -columns(split.getFirst())))
                .orElseThrow();
            var text = String.join(" ", words);
            var wrapped = BalancedWrap.wrap(
                text,
                FIXED_WIDTH_METRICS,
                new ViewPx(maxWidthColumns * CHARACTER_WIDTH_VIEW_PX)
            );

            assertThat(String.join(" ", wrapped)).isEqualTo(text);

            var split = wrapped.stream().map(line -> List.of(line.split(" "))).toList();

            assertThat(split.size()).as("lines of %s", wrapped).isEqualTo(best.size());
            assertThat(unusedSquares(split, maxWidthColumns)).as("balance of %s", wrapped)
                .isEqualTo(unusedSquares(best, maxWidthColumns));
            assertThat(columns(split.getFirst())).as("first line of %s", wrapped)
                .isEqualTo(columns(best.getFirst()));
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

    private static List<List<List<String>>> splitsOf(List<String> words) {
        if (words.isEmpty()) {
            return List.of(List.of());
        }

        var splits = new ArrayList<List<List<String>>>();

        for (var end = 1; end <= words.size(); end++) {
            for (var rest : splitsOf(words.subList(end, words.size()))) {
                var split = new ArrayList<List<String>>();
                split.add(words.subList(0, end));
                split.addAll(rest);
                splits.add(split);
            }
        }

        return splits;
    }

    private static int columns(List<String> line) {
        return String.join(" ", line).length();
    }

    private static int unusedSquares(List<List<String>> split, int maxWidthColumns) {
        return split.stream()
            .mapToInt(line -> Math.max(0, maxWidthColumns - columns(line)))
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
