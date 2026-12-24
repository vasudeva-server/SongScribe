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

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The wrap of a text into balanced lines.
 *
 * <p>Balanced means the fewest lines the width allows — the same count a greedy wrap
 * would use — divided so the lines come out as close to equal in length as those
 * breaks permit. This is the wrap a centered title wants: greedy alone fills each line
 * to the margin and leaves whatever is left over on the last one, which is how a title
 * ends up with a single trailing word under a full-width line.
 *
 * <p>Evenness is measured as the total squared slack — the sum, over every line
 * including the last, of the square of the width it leaves unused. Squaring is what
 * makes it a balance rather than a total: one line left far short costs more than
 * several left slightly short, so the minimum is the even split.
 */
public final class BalancedWrap {

    private static final Pattern LINE_FEED_PATTERN = Pattern.compile("\n");

    // Separates words when wrapping. Any whitespace run breaks a line, and the wrapped
    // result rejoins with single spaces, so how the words were spaced does not survive.
    private static final Pattern WHITESPACE_RUN_PATTERN = Pattern.compile("\\s+");

    // Stands for "no way to set these words in this many lines" while balancing. Never
    // added to, only compared against, so it needs no headroom.
    private static final long UNREACHABLE = Long.MAX_VALUE;

    private BalancedWrap() {}

    /**
     * Wraps {@code text} into balanced lines that fit within {@code maxWidth}, breaking
     * only at whitespace.
     *
     * <p>A line feed in {@code text} is honored rather than reflowed: it divides the text
     * into segments, each of which is balance-wrapped on its own and set below the one
     * before it. A segment holding no words contributes no line, so an author who breaks
     * twice in a row does not get a blank line out of it.
     *
     * @param text     the text to wrap; runs of whitespace separate words, and the result
     *                 carries single spaces between them however they were spaced here,
     *                 while a line feed ends the line it falls on
     * @param metrics  the metrics of the font the text will be drawn in, which decide
     *                 where the breaks fall
     * @param maxWidth the width in pixels a line may occupy
     * @return the wrapped lines, in order, top to bottom
     * @invariant the result is never empty; text with no words yields one empty line
     * @invariant no line in the result is empty, except the single empty line yielded by
     * text with no words
     * @invariant a line feed in {@code text} ends a line of the result, unless the stretch
     * it closes holds no words, in which case it contributes no line
     * @invariant a line exceeds {@code maxWidth} only when it holds a single word too wide
     * to fit, which is set on its own line rather than split
     * @invariant each segment uses the fewest lines {@code maxWidth} allows, so balancing
     * never costs vertical space
     * @invariant among equally balanced splits of a segment the one with the longest first
     * line wins, so a centered title is top-heavy rather than bottom-heavy
     * @invariant joining the result with single spaces yields {@code text} with each line
     * feed replaced by a space, stripped, with its whitespace runs collapsed — no word is
     * dropped, duplicated or reordered
     */
    public static List<String> wrap(String text, FontMetrics metrics, int maxWidth) {
        var lines = new ArrayList<String>();

        for (var segment : LINE_FEED_PATTERN.split(text, -1)) {
            lines.addAll(wrapSegment(segment, metrics, maxWidth));
        }

        if (lines.isEmpty()) {
            return List.of("");
        }

        return lines;
    }

    private static List<String> wrapSegment(String segment, FontMetrics metrics, int maxWidth) {
        var stripped = segment.strip();

        if (stripped.isEmpty()) {
            return List.of();
        }

        var widths = WordWidths.measure(stripped, metrics, maxWidth);
        var breaks = balancedBreaks(widths, widths.greedyLineCount());
        var lines = new ArrayList<String>(breaks.size());
        var from = 0;

        for (var to : breaks) {
            lines.add(String.join(" ", widths.words().subList(from, to)));
            from = to;
        }

        return lines;
    }

    /**
     * {@code widthUpTo[i]} is the width of the first {@code i} words on one line, each followed
     * by a space.
     */
    private record WordWidths(List<String> words, int[] widthUpTo, int spaceWidth, int maxWidth) {

        private static WordWidths measure(String strippedText, FontMetrics metrics, int maxWidth) {
            var words = List.of(WHITESPACE_RUN_PATTERN.split(strippedText));
            var spaceWidth = metrics.stringWidth(" ");
            var widthUpTo = new int[words.size() + 1];

            for (var i = 0; i < words.size(); i++) {
                widthUpTo[i + 1] = widthUpTo[i] + metrics.stringWidth(words.get(i)) + spaceWidth;
            }

            return new WordWidths(words, widthUpTo, spaceWidth, maxWidth);
        }

        private int count() {
            return words.size();
        }

        private int lineWidth(int from, int to) {
            return widthUpTo[to] - widthUpTo[from] - spaceWidth;
        }

        /** A single word too wide to fit still occupies one line. */
        private boolean fits(int from, int to) {
            return to - from == 1 || lineWidth(from, to) <= maxWidth;
        }

        /** Floored at zero so an over-wide single word counts as a full line. */
        private long slack(int from, int to) {
            return Math.max(0, maxWidth - lineWidth(from, to));
        }

        private int greedyLineCount() {
            var lineCount = 0;
            var from = 0;

            while (from < count()) {
                var to = from + 1;

                while (to < count() && fits(from, to + 1)) {
                    to++;
                }

                lineCount++;
                from = to;
            }

            return lineCount;
        }
    }

    private static List<Integer> balancedBreaks(WordWidths widths, int lineCount) {
        var wordCount = widths.count();

        // cost[k][i]: the least total squared slack for words[i..wordCount) set in exactly
        // k lines, and endOfLine[k][i] the first line's end index in that solution.
        var cost = new long[lineCount + 1][wordCount + 1];
        var endOfLine = new int[lineCount + 1][wordCount + 1];

        for (var row : cost) {
            Arrays.fill(row, UNREACHABLE);
        }

        // No words left and no lines left is the one way to have set everything.
        cost[0][wordCount] = 0;

        for (var k = 1; k <= lineCount; k++) {
            for (var i = wordCount - 1; i >= 0; i--) {
                // Widths grow with j, so once a candidate line no longer fits, no longer
                // one does.
                for (var j = i + 1; j <= wordCount && widths.fits(i, j); j++) {
                    var rest = cost[k - 1][j];

                    if (rest == UNREACHABLE) {
                        continue;
                    }

                    var slack = widths.slack(i, j);
                    var candidate = rest + slack * slack;

                    // Not-worse rather than better, so a tie goes to the longest first
                    // line: equally even splits are equally balanced, and a centered title
                    // reads best with its longer line on top.
                    if (candidate <= cost[k][i]) {
                        cost[k][i] = candidate;
                        endOfLine[k][i] = j;
                    }
                }
            }
        }

        // Reachable because lineCount came from a wrap that achieved it.
        var breaks = new ArrayList<Integer>(lineCount);
        var from = 0;

        for (var k = lineCount; k > 0; k--) {
            var to = endOfLine[k][from];
            breaks.add(to);
            from = to;
        }

        return breaks;
    }
}
