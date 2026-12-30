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

package songscribe.ui.component.score;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;
import songscribe.dom.TextRule;
import songscribe.dom.ViewPx;
import songscribe.font.InkBounds;
import songscribe.font.TextMeasurement;
import songscribe.ui.ViewScale;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Wraps, measures and draws one title-style text block for a component that sizes to exactly
 * what it draws: its width is the widest wrapped line, not the wrap width, and text with no
 * {@linkplain TextRule#hasVisibleText visible text} has size {@code (0, 0)}. Centering the block is
 * the parent's responsibility.
 * <p>
 * The block that {@link TitleKind#maxRenderedLines()} clips takes the overflow color, the same
 * as that of a staff line holding more than the staff can show, because both mean the page
 * shows less than the document holds.
 */
final class TitleText {

    /**
     * Everything one block is drawn from. {@code font} is in document pixels. Pass {@code font} and
     * {@code wrapWidthSs} unscaled: {@code scale} is the view scale that the block is shown at.
     */
    record Block(String text, Ss wrapWidthSs, Font font, ViewScale scale) {}

    /** The distance from the top of the ink of a line to that of the next, in ink heights. */
    private static final double LINE_HEIGHT_FACTOR = 1.2;

    /** {@code baselineViewPx} is the distance below the baseline of the first line. */
    private record MeasuredLine(String text, InkBounds inkViewPx, int baselineViewPx) {

        static MeasuredLine first(String text, Font viewFont) {
            return new MeasuredLine(text, TextMeasurement.inkBounds(text, viewFont), 0);
        }

        /**
         * Measured from ink to ink, not from baseline to baseline, so that the two lines never
         * overlap, also when only the lower one has tall letters or accented capitals.
         */
        MeasuredLine next(String nextText, Font viewFont) {
            var nextInkViewPx = TextMeasurement.inkBounds(nextText, viewFont);
            var distanceViewPx = inkViewPx.height() * LINE_HEIGHT_FACTOR
                - inkViewPx.aboveBaseline()
                + nextInkViewPx.aboveBaseline();

            return new MeasuredLine(nextText, nextInkViewPx, baselineViewPx + (int) Math.ceil(distanceViewPx));
        }

        /**
         * Rounded up: a fraction of a pixel left unreserved is a fraction clipped.
         */
        int widthViewPx() {
            return (int) Math.ceil(inkViewPx.width());
        }

        /**
         * The ink is what is centered, so a negative left bearing stays inside the component.
         * Fractional, so that a component sized to {@link #widthViewPx()} contains its widest line
         * exactly.
         */
        float centeredXViewPx(int containerWidthViewPx) {
            return (float) ((containerWidthViewPx - inkViewPx.width()) / 2 - inkViewPx.leftBearing());
        }
    }

    /**
     * {@code lines} is never empty, which rests on {@link TitleKind#maxRenderedLines()} being at
     * least 1, and on only text with {@linkplain TextRule#hasVisibleText visible text} being
     * measured. {@link BalancedWrap#wrap} gives no line exactly for text without it.
     */
    private record MeasuredText(FontMetrics metrics, List<MeasuredLine> lines, boolean clamped) {

        int maxWidthViewPx() {
            return lines.stream().mapToInt(MeasuredLine::widthViewPx).max().orElseThrow();
        }

        /** @return the distance from the baseline of the first line to the bottom of the block */
        int heightBelowFirstBaselineViewPx() {
            var lastLine = lines.getLast();
            var descentViewPx = metrics.getDescent();
            return lastLine.baselineViewPx() + descentViewPx + lastLine.inkViewPx().extraBelow(descentViewPx);
        }
    }

    /**
     * Everything {@link #measure} reads: equal keys must produce equal measurements.
     * {@link TitleKind#maxRenderedLines()} is left out because it is fixed for the kind that one
     * {@link TitleText} draws.
     */
    private record MeasureKey(String text, Font font, int lineWidthViewPx) {}

    private record Memo(MeasureKey key, MeasuredText measured) {}

    private final TitleKind kind;

    /** Null before the first measurement. */
    @Nullable
    private Memo memo;

    TitleText(TitleKind kind) {
        this.kind = kind;
    }

    /**
     * @return a size that holds the ink of glyphs that overshoot the nominal ascent and descent of
     *     their face, such as a deep script descender, so that bounds of this size do not clip it
     */
    Dimension preferredSizeViewPx(Block block) {
        if (!TextRule.hasVisibleText(block.text())) {
            return new Dimension(0, 0);
        }

        var measured = measure(block);
        var heightViewPx = firstBaselineViewPx(block, measured) + measured.heightBelowFirstBaselineViewPx();

        return new Dimension(measured.maxWidthViewPx(), heightViewPx);
    }

    /**
     * @param containerWidthViewPx the component's width; each line centers within it, not within the
     *                       wrap width, because the component is as wide as its widest line
     */
    void draw(Graphics2D g2, Block block, int containerWidthViewPx) {
        if (!TextRule.hasVisibleText(block.text())) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            var measured = measure(block);
            g2.setFont(measured.metrics().getFont());

            g2.setColor(
                measured.clamped()
                    ? ScoreColors.getOverflowColor()
                    : ScoreColors.ELEMENT_COLOR
            );

            var firstBaselineViewPx = firstBaselineViewPx(block, measured);

            for (var line : measured.lines()) {
                g2.drawString(
                    line.text(),
                    line.centeredXViewPx(containerWidthViewPx),
                    firstBaselineViewPx + line.baselineViewPx());
            }
        }
    }

    private int firstBaselineViewPx(Block block, MeasuredText measured) {
        return kind.firstBaselineViewPx(
            block.scale(), measured.metrics(), measured.lines().getFirst().inkViewPx());
    }

    private MeasuredText measure(Block block) {
        var scale = block.scale();
        var font = scale.toViewFont(block.font());
        var lineWidth = scale.toViewPx(block.wrapWidthSs());
        var key = new MeasureKey(block.text(), font, lineWidth.sizePx());
        var cached = memo;

        if (cached != null && key.equals(cached.key())) {
            return cached.measured();
        }

        var metrics = TextMeasurement.fontMetrics(font);
        var wrapped = BalancedWrap.wrap(
            block.text(),
            line -> new ViewPx(Math.ceil(TextMeasurement.textAdvance(font, line))),
            lineWidth);
        var renderedCount = Math.min(wrapped.size(), kind.maxRenderedLines());
        var lines = new ArrayList<MeasuredLine>();

        for (var line : wrapped.subList(0, renderedCount)) {
            lines.add(lines.isEmpty() ? MeasuredLine.first(line, font) : lines.getLast().next(line, font));
        }

        var measured = new MeasuredText(metrics, lines, renderedCount < wrapped.size());

        memo = new Memo(key, measured);

        return measured;
    }
}
