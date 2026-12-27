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
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

import songscribe.dom.TextRule;
import songscribe.dom.ViewPx;

/**
 * The wrap of a text into balanced lines, which is the wrap that a centered title wants: a greedy
 * wrap can leave a single word under a full-width line.
 */
final class BalancedWrap {

    private static final String LINE_FEED = "\n";

    // javaWhitespace is Character.isWhitespace, by which String.strip also strips.
    private static final Pattern RUN_PATTERN = Pattern.compile("\\P{javaWhitespace}+");

    private static final Pattern ASCII_WHITE_SPACE_PATTERN = Pattern.compile("\\s+");

    // Never added to, only compared against, so it needs no headroom.
    private static final long UNREACHABLE = Long.MAX_VALUE;

    private BalancedWrap() {}

    /**
     * A segment is the part of {@code text} between two line feeds, {@linkplain String#strip()
     * stripped}. White space is what {@link Character#isWhitespace(char)} accepts, so a no-break
     * space is not white space. A word is a run of characters that are not white space and that has
     * visible text, as {@link TextRule#hasVisibleText} defines it, so a no-break space holds two
     * words together. A gap is everything from the end of one word to the start of the next. What
     * stands in a segment before its first word or after its last belongs to that word.
     *
     * @param widthOf the width of a whole line as it is painted, at the same zoom as
     *                {@code maxWidth}, in whole pixels, rounded up
     * @invariant the result is empty exactly when {@code text} has no visible text, as
     *     {@link TextRule#hasVisibleText} defines it
     * @invariant every line of the result has visible text
     * @invariant a line feed in {@code text} ends a line of the result, unless the segment
     *     it closes holds no words, in which case that segment gives no line
     * @invariant a gap inside a line is one space when it holds only ASCII white space, and is
     *     otherwise as typed; the gap at which a line breaks is in no line
     * @invariant a line exceeds {@code maxWidth} only when it holds a single word too wide
     *     to fit, which is set on its own line rather than split
     * @invariant each segment uses the fewest lines {@code maxWidth} allows, so balancing
     *     never costs vertical space
     * @invariant of the splits of a segment into that many lines, the result has the least sum,
     *     over every line including the last, of the square of the width that the line leaves
     *     unused, where a line wider than {@code maxWidth} leaves none
     * @invariant among equally balanced splits of a segment the one with the longest first
     *     line wins, so a centered title is top-heavy rather than bottom-heavy
     * @invariant no word is dropped, duplicated or reordered
     */
    static List<String> wrap(String text, Function<String, ViewPx> widthOf, ViewPx maxWidth) {
        var maxWidthViewPx = maxWidth.sizePx();
        var lines = new ArrayList<String>();

        for (var segment : text.split(LINE_FEED)) {
            var candidates = candidateLines(Segment.of(segment.strip()), widthOf, maxWidthViewPx);
            lines.addAll(balancedLines(candidates, greedyLineCount(candidates), maxWidthViewPx));
        }

        return lines;
    }

    /** Where a word stands in the drawn text of its segment. */
    private record WordSpan(int start, int end) {}

    /**
     * @param drawnText the segment as it is drawn when it stands on one line
     */
    private record Segment(String drawnText, List<WordSpan> words) {

        private static Segment of(String strippedText) {
            var runs = RUN_PATTERN.matcher(strippedText)
                .results()
                .filter(run -> TextRule.hasVisibleText(run.group()))
                .toList();
            var drawnText = new StringBuilder();
            var words = new ArrayList<WordSpan>(runs.size());
            var typedEnd = 0;

            for (var i = 0; i < runs.size(); i++) {
                var run = runs.get(i);
                var typedStart = 0;

                if (i > 0) {
                    typedStart = run.start();
                    drawnText.append(drawnGap(strippedText.substring(typedEnd, typedStart)));
                }

                typedEnd = i == runs.size() - 1 ? strippedText.length() : run.end();

                var start = drawnText.length();
                drawnText.append(strippedText, typedStart, typedEnd);
                words.add(new WordSpan(start, drawnText.length()));
            }

            return new Segment(drawnText.toString(), words);
        }

        private static String drawnGap(String typedGap) {
            return ASCII_WHITE_SPACE_PATTERN.matcher(typedGap).matches() ? " " : typedGap;
        }

        private String line(int firstWord, int lastWord) {
            return drawnText.substring(words.get(firstWord).start(), words.get(lastWord).end());
        }
    }

    private record CandidateLine(String text, int widthViewPx, boolean isSingleWord) {

        /** A single word too wide to fit still occupies one line. */
        private boolean fits(int maxWidthViewPx) {
            return isSingleWord || widthViewPx <= maxWidthViewPx;
        }

        /** Floored at zero so an over-wide single word counts as a full line. */
        private long unusedViewPx(int maxWidthViewPx) {
            return Math.max(0, maxWidthViewPx - widthViewPx);
        }
    }

    /**
     * @return for each word, the lines that start at that word and fit, the first of one word and each
     *     further one a word longer
     */
    private static List<List<CandidateLine>> candidateLines(
        Segment segment, Function<String, ViewPx> widthOf, int maxWidthViewPx
    ) {
        var wordCount = segment.words().size();
        var candidates = new ArrayList<List<CandidateLine>>(wordCount);

        for (var i = 0; i < wordCount; i++) {
            var linesFromWord = new ArrayList<CandidateLine>();

            for (var j = i; j < wordCount; j++) {
                var text = segment.line(i, j);
                var line = new CandidateLine(text, widthOf.apply(text).sizePx(), i == j);

                if (!line.fits(maxWidthViewPx)) {
                    break;
                }

                linesFromWord.add(line);
            }

            candidates.add(linesFromWord);
        }

        return candidates;
    }

    private static int greedyLineCount(List<List<CandidateLine>> candidates) {
        var lineCount = 0;

        for (var i = 0; i < candidates.size(); i += candidates.get(i).size()) {
            lineCount++;
        }

        return lineCount;
    }

    private static List<String> balancedLines(
        List<List<CandidateLine>> candidates, int lineCount, int maxWidthViewPx
    ) {
        var wordCount = candidates.size();

        // cost[k][i]: the least total squared unused width for words[i..wordCount) set in exactly
        // k lines, and lineLength[k][i] the number of words on the first line in that solution.
        var cost = new long[lineCount + 1][wordCount + 1];
        var lineLength = new int[lineCount + 1][wordCount + 1];

        for (var row : cost) {
            Arrays.fill(row, UNREACHABLE);
        }

        // No words left and no lines left is the one way to have set everything.
        cost[0][wordCount] = 0;

        for (var k = 1; k <= lineCount; k++) {
            for (var i = wordCount - 1; i >= 0; i--) {
                var length = 0;

                for (var line : candidates.get(i)) {
                    length++;
                    var rest = cost[k - 1][i + length];

                    if (rest == UNREACHABLE) {
                        continue;
                    }

                    var unusedViewPx = line.unusedViewPx(maxWidthViewPx);
                    var totalCost = rest + unusedViewPx * unusedViewPx;

                    // Not-worse rather than better, so a tie goes to the longest first
                    // line: equally even splits are equally balanced, and a centered title
                    // reads best with its longer line on top.
                    if (totalCost <= cost[k][i]) {
                        cost[k][i] = totalCost;
                        lineLength[k][i] = length;
                    }
                }
            }
        }

        // Reachable because lineCount came from a wrap that achieved it.
        var lines = new ArrayList<String>(lineCount);
        var from = 0;

        for (var k = lineCount; k > 0; k--) {
            var length = lineLength[k][from];
            lines.add(candidates.get(from).get(length - 1).text());
            from += length;
        }

        return lines;
    }
}
