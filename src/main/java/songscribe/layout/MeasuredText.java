/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.layout;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocumentScale;
import songscribe.dom.LineBudget;
import songscribe.dom.Ss;
import songscribe.dom.TextRule;
import songscribe.font.InkBounds;
import songscribe.font.TextMeasurement;

/**
 * The measured lines of a text that stands above or below the staves. Immutable. Its geometry is the
 * same at every zoom and on paper.
 * <p>
 * Text with no {@linkplain TextRule#hasVisibleText visible text} has no lines and size zero.
 * <p>
 * This is not a {@link TextBlock}: the fonts of a {@code TextBlock} are sized in staff spaces, for
 * drawing inside the staff-space transform. The fonts here are sized in document pixels, because this
 * text is drawn outside that transform, on whole pixels on the screen.
 */
public final class MeasuredText {

    /** The distance from the top of the ink of a balanced line to that of the next, in ink heights. */
    private static final double INK_LINE_HEIGHT_FACTOR = 1.2;

    private static final MeasuredText EMPTY = new MeasuredText(List.of(), new Ss(0), false);

    /**
     * One line. No two lines of a text overlap. The top of the first is 0, and the bottom of the last
     * is the height of the text.
     *
     * @param font sized in document pixels
     * @param x the drawing origin, from the left edge of the text
     * @param baseline measured down from the top of the text
     * @param top measured down from the top of the text
     * @param bottom measured down from the top of the text
     * @param ink {@code null} for a blank line
     */
    public record Line(
        String text, Font font, Ss x, Ss baseline, Ss top, Ss bottom, @Nullable InkSpan ink
    ) {

        public boolean isBlank() {
            return !TextRule.hasVisibleText(text);
        }

        private Line movedDown(double distanceSs) {
            return new Line(
                text,
                font,
                x,
                new Ss(baseline.value() + distanceSs),
                new Ss(top.value() + distanceSs),
                new Ss(bottom.value() + distanceSs),
                ink);
        }
    }

    /**
     * Where the ink starts and ends, each from the left edge of the text. The ink of a letter can reach
     * past either end of its advance width, so {@code left} can be negative, and {@code right} can be
     * greater than the width of the text.
     */
    public record InkSpan(Ss left, Ss right) {

        InkSpan union(InkSpan other) {
            return new InkSpan(
                new Ss(Math.min(left.value(), other.left.value())),
                new Ss(Math.max(right.value(), other.right.value())));
        }
    }

    /**
     * A text with a header above it.
     *
     * @param gap the space between the bottom of {@code header} and the top of {@code body}
     */
    public record Headed(MeasuredText header, Ss gap, MeasuredText body) {}

    /**
     * A text to set in balanced lines, each centered by its ink.
     *
     * @param font sized in document pixels
     * @param lineBudget the most lines; those past it are left out
     */
    public record BalancedWrapping(
        String text, Font font, Ss wrapWidth, LineBudget lineBudget, FirstBaseline firstBaseline
    ) {}

    /** Where the first line of a balanced text stands. */
    public sealed interface FirstBaseline {

        /** The ink of the first line starts at the top of the text. */
        record InkAtTop() implements FirstBaseline {}

        /**
         * The ascent of the font, or the ink of the first line when that is taller, starts
         * {@code gap} below the top of the text.
         */
        record BelowGap(Ss gap) implements FirstBaseline {}
    }

    private final List<Line> lines;

    private final Ss width;

    private final boolean hasOmittedLines;

    private MeasuredText(List<Line> lines, Ss width, boolean hasOmittedLines) {
        this.lines = List.copyOf(lines);
        this.width = width;
        this.hasOmittedLines = hasOmittedLines;
    }

    /**
     * @param text gives one line for each of its lines, blank ones included, with one left edge
     * @param font sized in document pixels
     */
    public static MeasuredText of(String text, Font font) {
        // The limit of -1 keeps the empty lines at the end of the text.
        return withOneLeftEdge(List.of(text.split(TextRule.LINE_FEED, -1)), font);
    }

    /**
     * The width of the result is the advance of its widest line, not the wrap width, so a caller that
     * centers the text centers what shows of it.
     *
     * @param text each of its lines wraps on its own, blank ones included, with one left edge
     * @param font sized in document pixels
     * @param wrapWidth only a single word that is too wide, which is not split, goes past it
     */
    public static MeasuredText paragraphs(String text, Font font, Ss wrapWidth) {
        return withOneLeftEdge(LineWrap.greedy(text, widthIn(font), wrapWidth), font);
    }

    private static Function<String, Ss> widthIn(Font font) {
        return line -> TextMeasurement.textWidthSs(font, line);
    }

    private static MeasuredText withOneLeftEdge(List<String> textLines, Font font) {
        if (textLines.stream().noneMatch(TextRule::hasVisibleText)) {
            return EMPTY;
        }

        var ascentSs = TextMeasurement.fontAscentSs(font).value();
        var lineHeightSs = ascentSs
            + TextMeasurement.fontDescentSs(font).value()
            + TextMeasurement.fontLeadingSs(font).value();
        var lines = new ArrayList<Line>();

        for (var line : textLines) {
            var topSs = lines.size() * lineHeightSs;
            var bottomSs = (lines.size() + 1) * lineHeightSs;
            var ink = TextRule.hasVisibleText(line) ? InkLine.of(line, font).spanFrom(0) : null;
            lines.add(new Line(
                line, font, new Ss(0), new Ss(topSs + ascentSs), new Ss(topSs), new Ss(bottomSs), ink));
        }

        var widthSs = DocumentScale.pxToSs(TextMeasurement.widestLineAdvance(font, textLines));
        return new MeasuredText(lines, new Ss(widthSs), false);
    }

    public static MeasuredText headed(Headed headed) {
        var header = headed.header();
        var body = headed.body();
        var bodyTopSs = header.height().value() + headed.gap().value();
        var lines = Stream.concat(
            header.lines.stream(), body.lines.stream().map(line -> line.movedDown(bodyTopSs))).toList();
        var widthSs = Math.max(header.width.value(), body.width.value());

        return new MeasuredText(lines, new Ss(widthSs), header.hasOmittedLines || body.hasOmittedLines);
    }

    /** The width of the result is that of the widest ink, not the wrap width. */
    public static MeasuredText balanced(BalancedWrapping wrapping) {
        var font = wrapping.font();
        var wrapped = LineWrap.balanced(wrapping.text(), widthIn(font), wrapping.wrapWidth());

        if (wrapped.isEmpty()) {
            return EMPTY;
        }

        var lineCount = Math.min(wrapped.size(), wrapping.lineBudget().lines());
        var inkLines = wrapped.subList(0, lineCount).stream().map(line -> InkLine.of(line, font)).toList();
        var widthSs = inkLines.stream().mapToDouble(InkLine::widthSs).max().orElseThrow();
        var lines = new ArrayList<Line>(lineCount);
        var baselineSs = firstBaselineSs(wrapping, inkLines.getFirst());
        var topSs = 0.0;

        for (var i = 0; i < lineCount; i++) {
            var inkLine = inkLines.get(i);

            if (i > 0) {
                var previous = inkLines.get(i - 1);
                topSs = baselineSs - previous.aboveSs() + previous.heightSs() * INK_LINE_HEIGHT_FACTOR;
                baselineSs = topSs + inkLine.aboveSs();
            }

            // Script faces such as Sign Painter draw ink past their nominal descent.
            var belowSs = i == lineCount - 1
                ? Math.max(TextMeasurement.fontDescentSs(font).value(), inkLine.belowSs())
                : inkLine.belowSs();

            // The ink is what is centered, so a negative left bearing stays inside the text.
            var xSs = (widthSs - inkLine.widthSs()) / 2 - inkLine.leftBearingSs();
            lines.add(new Line(
                inkLine.text(),
                font,
                new Ss(xSs),
                new Ss(baselineSs),
                new Ss(topSs),
                new Ss(baselineSs + belowSs),
                inkLine.spanFrom(xSs)));
        }

        return new MeasuredText(lines, new Ss(widthSs), lineCount < wrapped.size());
    }

    private static double firstBaselineSs(BalancedWrapping wrapping, InkLine firstLine) {
        return switch (wrapping.firstBaseline()) {
            case FirstBaseline.InkAtTop() -> firstLine.aboveSs();
            case FirstBaseline.BelowGap(var gap) -> gap.value()
                + Math.max(TextMeasurement.fontAscentSs(wrapping.font()).value(), firstLine.aboveSs());
        };
    }

    /** The extent of the ink of one line, from its drawing origin. */
    private record InkLine(String text, InkBounds inkDocPx) {

        private static InkLine of(String text, Font font) {
            return new InkLine(text, TextMeasurement.inkBounds(text, font));
        }

        private double widthSs() {
            return DocumentScale.pxToSs(inkDocPx.width());
        }

        private double heightSs() {
            return DocumentScale.pxToSs(inkDocPx.height());
        }

        private double leftBearingSs() {
            return DocumentScale.pxToSs(inkDocPx.leftBearing());
        }

        private double aboveSs() {
            return DocumentScale.pxToSs(inkDocPx.aboveBaseline());
        }

        private double belowSs() {
            return DocumentScale.pxToSs(inkDocPx.belowBaseline());
        }

        private InkSpan spanFrom(double originXSs) {
            var leftSs = originXSs + leftBearingSs();

            return new InkSpan(new Ss(leftSs), new Ss(leftSs + widthSs()));
        }
    }

    /**
     * The top of the first of these lines is at 0. Every X and the width are those of the whole text,
     * so all the parts of a text have one left edge. The ink is that of these lines only.
     *
     * @param rows holds at least one row; a row is the line with the same index
     */
    public MeasuredText part(RowRange rows) {
        var partLines = lines.subList(rows.first(), rows.end());
        var topSs = partLines.getFirst().top().value();
        var movedLines = partLines.stream().map(line -> line.movedDown(-topSs)).toList();

        return new MeasuredText(movedLines, width, hasOmittedLines);
    }

    /** From the top. */
    public List<Line> lines() {
        return lines;
    }

    public Ss width() {
        return width;
    }

    /**
     * From the start of the ink of the leftmost line to the end of that of the rightmost. The text must
     * have a line with visible text.
     */
    public InkSpan ink() {
        return lines.stream()
            .map(Line::ink)
            .filter(Objects::nonNull)
            .reduce(InkSpan::union)
            .orElseThrow(() -> new IllegalStateException("A text with no visible line has no ink"));
    }

    public Ss height() {
        return lines.isEmpty() ? new Ss(0) : lines.getLast().bottom();
    }

    /** Whether the text has all its lines. A place on a page can still be too narrow for it. */
    public ContentFit contentFit() {
        return hasOmittedLines ? ContentFit.CUT : ContentFit.FITS;
    }
}
