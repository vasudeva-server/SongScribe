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

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import songscribe.dom.ViewPx;

/**
 * The wrap of a text into balanced lines, which is the wrap that a centered title wants: a greedy
 * wrap can leave a single word under a full-width line.
 */
final class BalancedWrap {

    private static final Pattern WHITESPACE_RUN_PATTERN = Pattern.compile("\\s+");

    // Never added to, only compared against, so it needs no headroom.
    private static final long UNREACHABLE = Long.MAX_VALUE;

    private BalancedWrap() {}

    /**
     * Words are separated by runs of ASCII white space, so a no-break space holds two words
     * together. A segment is the part of {@code text} between two line feeds.
     *
     * @param metrics  of the font as it is drawn, at the same zoom as {@code maxWidth}
     * @invariant the result is never empty; text with no words yields one empty line
     * @invariant no line in the result is empty, except the single empty line yielded by
     *     text with no words
     * @invariant a line feed in {@code text} ends a line of the result, unless the segment
     *     it closes holds no words, in which case that segment gives no line
     * @invariant a line exceeds {@code maxWidth} only when it holds a single word too wide
     *     to fit, which is set on its own line rather than split
     * @invariant each segment uses the fewest lines {@code maxWidth} allows, so balancing
     *     never costs vertical space
     * @invariant of the splits of a segment into that many lines, the result has the least sum,
     *     over every line including the last, of the square of the width that the line leaves
     *     unused, where a line wider than {@code maxWidth} leaves none
     * @invariant among equally balanced splits of a segment the one with the longest first
     *     line wins, so a centered title is top-heavy rather than bottom-heavy
     * @invariant joining the result with single spaces yields {@code text} with each line
     *     feed replaced by a space, stripped, with its white space runs collapsed: no word is
     *     dropped, duplicated or reordered
     */
    static List<String> wrap(String text, FontMetrics metrics, ViewPx maxWidth) {
        var maxWidthViewPx = maxWidth.sizePx();
        var lines = new ArrayList<String>();

        text.lines().forEach(segment -> lines.addAll(wrapSegment(segment, metrics, maxWidthViewPx)));

        if (lines.isEmpty()) {
            return List.of("");
        }

        return lines;
    }

    private static List<String> wrapSegment(String segment, FontMetrics metrics, int maxWidthViewPx) {
        var stripped = segment.strip();

        if (stripped.isEmpty()) {
            return List.of();
        }

        var widths = WordWidths.measure(stripped, metrics, maxWidthViewPx);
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
     * {@code widthUpToViewPx[i]} is the width of the first {@code i} words on one line, each followed
     * by a space.
     */
    private record WordWidths(List<String> words, int[] widthUpToViewPx, int spaceWidthViewPx, int maxWidthViewPx) {

        private static WordWidths measure(String strippedText, FontMetrics metrics, int maxWidthViewPx) {
            var words = List.of(WHITESPACE_RUN_PATTERN.split(strippedText));
            var spaceWidthViewPx = metrics.stringWidth(" ");
            var widthUpToViewPx = new int[words.size() + 1];

            for (var i = 0; i < words.size(); i++) {
                widthUpToViewPx[i + 1] = widthUpToViewPx[i] + metrics.stringWidth(words.get(i)) + spaceWidthViewPx;
            }

            return new WordWidths(words, widthUpToViewPx, spaceWidthViewPx, maxWidthViewPx);
        }

        private int count() {
            return words.size();
        }

        private int lineWidthViewPx(int from, int to) {
            return widthUpToViewPx[to] - widthUpToViewPx[from] - spaceWidthViewPx;
        }

        /** A single word too wide to fit still occupies one line. */
        private boolean fits(int from, int to) {
            return to - from == 1 || lineWidthViewPx(from, to) <= maxWidthViewPx;
        }

        /** Floored at zero so an over-wide single word counts as a full line. */
        private long slackViewPx(int from, int to) {
            return Math.max(0, maxWidthViewPx - lineWidthViewPx(from, to));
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

                    var slackViewPx = widths.slackViewPx(i, j);
                    var candidate = rest + slackViewPx * slackViewPx;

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
