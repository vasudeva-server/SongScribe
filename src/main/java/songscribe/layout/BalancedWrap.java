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
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

import songscribe.dom.Ss;
import songscribe.dom.TextRule;

/**
 * The wrap of a text into balanced lines, which is the wrap that a centered title wants: a greedy
 * wrap can leave a single word under a full-width line.
 */
final class BalancedWrap {

    private static final String LINE_FEED = "\n";

    // javaWhitespace is Character.isWhitespace, by which String.strip also strips.
    private static final Pattern RUN_PATTERN = Pattern.compile("\\P{javaWhitespace}+");

    private static final Pattern ASCII_WHITE_SPACE_PATTERN = Pattern.compile("\\s+");

    private static final double UNREACHABLE = Double.POSITIVE_INFINITY;

    /**
     * In square staff spaces. It absorbs the rounding in measured widths, so that two splits that
     * leave the same widths unused are equally balanced. It is far below any difference that shows.
     */
    static final double EQUAL_BALANCE_TOLERANCE = 1e-3;

    private BalancedWrap() {}

    /**
     * A segment is the part of {@code text} between two line feeds, {@linkplain String#strip()
     * stripped}. White space is what {@link Character#isWhitespace(char)} accepts, so a no-break
     * space is not white space. A word is a run of characters that are not white space and that has
     * visible text, as {@link TextRule#hasVisibleText} defines it, so a no-break space holds two
     * words together. A gap is everything from the end of one word to the start of the next. What
     * stands in a segment before its first word or after its last belongs to that word.
     *
     * @param widthOf the width of a whole line as it is painted, not rounded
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
     * @invariant the cost of a split is the sum, over every line including the last, of the square
     *     of the width in staff spaces that the line leaves unused, where a line wider than
     *     {@code maxWidth} leaves none. The splits of a segment into that many lines whose cost is
     *     at most {@value #EQUAL_BALANCE_TOLERANCE} above the least cost are equally balanced, and
     *     the result is one of them.
     * @invariant among equally balanced splits of a segment the one with the longest first
     *     line wins, so a centered title is top-heavy rather than bottom-heavy
     * @invariant no word is dropped, duplicated or reordered
     */
    static List<String> wrap(String text, Function<String, Ss> widthOf, Ss maxWidth) {
        var maxWidthSs = maxWidth.value();
        var lines = new ArrayList<String>();

        for (var segment : text.split(LINE_FEED)) {
            var candidates = candidateLines(Segment.of(segment.strip()), widthOf, maxWidthSs);
            lines.addAll(balancedLines(candidates, greedyLineCount(candidates), maxWidthSs));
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

    private record CandidateLine(String text, double widthSs, boolean isSingleWord) {

        /** A single word too wide to fit still occupies one line. */
        private boolean fits(double maxWidthSs) {
            return isSingleWord || widthSs <= maxWidthSs;
        }

        /** An over-wide single word counts as a full line. */
        private double cost(double maxWidthSs) {
            var unusedSs = Math.max(0, maxWidthSs - widthSs);
            return unusedSs * unusedSs;
        }
    }

    /**
     * @return for each word, the lines that start at that word and fit, the first of one word and each
     *     further one a word longer
     */
    private static List<List<CandidateLine>> candidateLines(
        Segment segment, Function<String, Ss> widthOf, double maxWidthSs
    ) {
        var wordCount = segment.words().size();
        var candidates = new ArrayList<List<CandidateLine>>(wordCount);

        for (var i = 0; i < wordCount; i++) {
            var linesFromWord = new ArrayList<CandidateLine>();

            for (var j = i; j < wordCount; j++) {
                var text = segment.line(i, j);
                var line = new CandidateLine(text, widthOf.apply(text).value(), i == j);

                if (!line.fits(maxWidthSs)) {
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
        List<List<CandidateLine>> candidates, int lineCount, double maxWidthSs
    ) {
        var wordCount = candidates.size();

        // leastCost[k][i]: the least cost of words[i..wordCount) set in exactly k lines.
        var leastCost = new double[lineCount + 1][wordCount + 1];

        for (var row : leastCost) {
            Arrays.fill(row, UNREACHABLE);
        }

        // No words left and no lines left is the one way to have set everything.
        leastCost[0][wordCount] = 0;

        for (var k = 1; k <= lineCount; k++) {
            for (var i = wordCount - 1; i >= 0; i--) {
                var restStart = i;

                for (var line : candidates.get(i)) {
                    restStart++;
                    leastCost[k][i] = Math.min(
                        leastCost[k][i], line.cost(maxWidthSs) + leastCost[k - 1][restStart]);
                }
            }
        }

        // Reachable because lineCount came from a wrap that achieved it.
        var allowedCost = leastCost[lineCount][0] + EQUAL_BALANCE_TOLERANCE;
        var lines = new ArrayList<String>(lineCount);
        var start = 0;

        for (var k = lineCount; k > 0; k--) {
            var linesFromWord = candidates.get(start);
            var leastRestCost = leastCost[k - 1];
            var length = linesFromWord.size();

            while (linesFromWord.get(length - 1).cost(maxWidthSs) + leastRestCost[start + length] > allowedCost) {
                length--;
            }

            var line = linesFromWord.get(length - 1);
            lines.add(line.text());
            start += length;

            // The subtraction can round to just below the least cost of the rest, which no line meets.
            allowedCost = Math.max(allowedCost - line.cost(maxWidthSs), leastRestCost[start]);
        }

        return lines;
    }
}
