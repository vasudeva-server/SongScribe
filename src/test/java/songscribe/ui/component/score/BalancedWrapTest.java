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
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ViewPx;

import static org.assertj.core.api.Assertions.assertThat;

class BalancedWrapTest extends UnitTest {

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
     * @param expectedLines   joined with single spaces, they are every word of {@code text} in
     *                        order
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
}
