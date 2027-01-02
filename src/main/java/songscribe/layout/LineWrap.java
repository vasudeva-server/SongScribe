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
import java.util.function.IntFunction;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import songscribe.dom.CreditedName;
import songscribe.dom.Ss;
import songscribe.dom.TextRule;

/**
 * The two wraps of a text into lines: {@link #balanced} for a centered title, where a greedy wrap can
 * leave a single word under a full-width line, and {@link #greedy} for a paragraph with a left edge.
 * <p>
 * A typed line is a part of the text between two line feeds. White space is what
 * {@link Character#isWhitespace(char)} accepts, so a no-break space is not white space. A word is a
 * run of characters that are not white space and that has visible text, as
 * {@link TextRule#hasVisibleText} defines it, so a no-break space holds two words together.
 * The name of Sri Chinmoy is held together in the same way: a no-break space replaces the space in it,
 * also in the lines of the result. A gap is
 * everything from the end of one word to the start of the next. What a wrap keeps of a typed line
 * before its first word or after its last belongs to that word.
 */
final class LineWrap {

    // javaWhitespace is Character.isWhitespace, by which String.strip also strips.
    private static final Pattern RUN_PATTERN = Pattern.compile("\\P{javaWhitespace}+");

    private static final Pattern ASCII_WHITE_SPACE_PATTERN = Pattern.compile("\\s+");

    private static final char NO_BREAK_SPACE = '\u00A0';

    private static final String SRI_CHINMOY = CreditedName.SRI_CHINMOY.text();

    private static final String UNBREAKABLE_SRI_CHINMOY = SRI_CHINMOY.replace(' ', NO_BREAK_SPACE);

    private static final double UNREACHABLE = Double.POSITIVE_INFINITY;

    /**
     * In square staff spaces. It absorbs the rounding in measured widths, so that two splits that
     * leave the same widths unused are equally balanced. It is far below any difference that shows.
     */
    static final double EQUAL_BALANCE_TOLERANCE = 1e-3;

    private LineWrap() {}

    /**
     * A segment is a typed line, {@linkplain String#strip() stripped} at both ends.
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
    static List<String> balanced(String text, Function<String, Ss> widthOf, Ss maxWidth) {
        var maxWidthSs = maxWidth.value();
        var lines = new ArrayList<String>();

        for (var typedLine : text.split(TextRule.LINE_FEED)) {
            var candidates = candidateLines(Segment.of(typedLine.strip()), widthOf, maxWidthSs);
            lines.addAll(balancedLines(candidates, greedyLineCount(candidates), maxWidthSs));
        }

        return lines;
    }

    /**
     * @param widthOf the width of a whole line as it is painted, not rounded
     * @invariant each typed line gives one or more lines of its own, in order, and no line holds text
     *     of two typed lines
     * @invariant a typed line with no visible text, as {@link TextRule#hasVisibleText} defines it,
     *     gives one line with no visible text
     * @invariant white space at the start of a typed line stays at the start of its first line,
     *     because it can be an indent; white space at the end of a typed line is in no line
     * @invariant each line holds as many words as {@code maxWidth} allows
     * @invariant a line exceeds {@code maxWidth} only when it holds a single word too wide to fit,
     *     which is not split
     * @invariant a gap inside a line is one space when it holds only ASCII white space, and is
     *     otherwise as typed; the gap at which a line breaks is in no line
     * @invariant no word is dropped, duplicated or reordered
     */
    static List<String> greedy(String text, Function<String, Ss> widthOf, Ss maxWidth) {
        var maxWidthSs = maxWidth.value();
        var lines = new ArrayList<String>();

        // The limit of -1 keeps the empty typed lines at the end of the text.
        for (var typedLine : text.split(TextRule.LINE_FEED, -1)) {
            var segment = Segment.of(typedLine.stripTrailing());
            var wordCount = segment.words().size();

            if (wordCount == 0) {
                lines.add("");
            } else {
                greedyLines(wordCount, firstWord -> linesFrom(firstWord, segment, widthOf, maxWidthSs))
                    .forEach(line -> lines.add(line.text()));
            }
        }

        return lines;
    }

    /** Where a word stands in the drawn text of its segment. */
    private record WordSpan(int start, int end) {}

    /**
     * The words of one line, by their indexes in the segment.
     *
     * @param last is part of the line
     */
    private record LineWords(int first, int last) {}

    /**
     * @param drawnText the segment as it is drawn when it stands on one line
     */
    private record Segment(String drawnText, List<WordSpan> words) {

        private static Segment of(String typedLine) {
            var typedText = typedLine.replace(SRI_CHINMOY, UNBREAKABLE_SRI_CHINMOY);
            var runs = RUN_PATTERN.matcher(typedText)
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
                    drawnText.append(drawnGap(typedText.substring(typedEnd, typedStart)));
                }

                typedEnd = i == runs.size() - 1 ? typedText.length() : run.end();

                var start = drawnText.length();
                drawnText.append(typedText, typedStart, typedEnd);
                words.add(new WordSpan(start, drawnText.length()));
            }

            return new Segment(drawnText.toString(), words);
        }

        private static String drawnGap(String typedGap) {
            return ASCII_WHITE_SPACE_PATTERN.matcher(typedGap).matches() ? " " : typedGap;
        }

        private String line(LineWords lineWords) {
            return drawnText.substring(words.get(lineWords.first()).start(), words.get(lineWords.last()).end());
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

    /** @return for each word, its {@link #linesFrom} */
    private static List<List<CandidateLine>> candidateLines(
        Segment segment, Function<String, Ss> widthOf, double maxWidthSs
    ) {
        return IntStream.range(0, segment.words().size())
            .mapToObj(firstWord -> linesFrom(firstWord, segment, widthOf, maxWidthSs))
            .toList();
    }

    /**
     * @return the lines that start at {@code firstWord} and fit, the first of one word and each further
     *     one a word longer; never empty
     */
    private static List<CandidateLine> linesFrom(
        int firstWord, Segment segment, Function<String, Ss> widthOf, double maxWidthSs
    ) {
        var lines = new ArrayList<CandidateLine>();

        for (var lastWord = firstWord; lastWord < segment.words().size(); lastWord++) {
            var text = segment.line(new LineWords(firstWord, lastWord));
            var line = new CandidateLine(text, widthOf.apply(text).value(), firstWord == lastWord);

            if (!line.fits(maxWidthSs)) {
                break;
            }

            lines.add(line);
        }

        return lines;
    }

    private static int greedyLineCount(List<List<CandidateLine>> candidates) {
        return greedyLines(candidates.size(), candidates::get).size();
    }

    /**
     * @param linesFromWord gives, for the index of a word, the lines that start there, as
     *     {@link #linesFrom} does
     */
    private static List<CandidateLine> greedyLines(
        int wordCount, IntFunction<List<CandidateLine>> linesFromWord
    ) {
        var lines = new ArrayList<CandidateLine>();
        var firstWord = 0;

        while (firstWord < wordCount) {
            var candidates = linesFromWord.apply(firstWord);
            lines.add(candidates.getLast());
            firstWord += candidates.size();
        }

        return lines;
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
