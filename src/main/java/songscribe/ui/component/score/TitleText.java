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
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;
import songscribe.font.TextMeasurement;
import songscribe.ui.ViewScale;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Wraps, measures and draws one title-style text block for a component that sizes to exactly
 * what it draws: its width is the widest wrapped line, not the wrap width, and text with no words
 * has size {@code (0, 0)}. Centering the block is the parent's responsibility.
 * <p>
 * The block that {@link TitleKind#maxRenderedLines()} clips takes the overflow color, the same
 * as that of a staff line holding more than the staff can show, because both mean the page
 * shows less than the document holds.
 */
final class TitleText {

    /**
     * Everything one block is drawn from. {@code font} is in document pixels; the block applies
     * {@code scale} to it and to {@code wrapWidthSs}.
     */
    record Block(String text, Ss wrapWidthSs, Font font, ViewScale scale) {}

    private record MeasuredLine(String text, Rectangle2D inkViewPx) {

        /**
         * Rounded up: a fraction of a pixel left unreserved is a fraction clipped.
         */
        int widthViewPx() {
            return (int) Math.ceil(inkViewPx.getWidth());
        }

        /**
         * Centers the ink, not the advance box, and pulls a negative left bearing back inside the
         * component. Fractional, so a component sized to {@link #widthViewPx()} contains its widest
         * line exactly.
         */
        float centeredXViewPx(int containerWidthViewPx) {
            return (float) ((containerWidthViewPx - inkViewPx.getWidth()) / 2 - inkViewPx.getX());
        }
    }

    /**
     * {@code lines} is never empty: {@link #topInkPaddingViewPx} and {@link #bottomInkPaddingViewPx}
     * index it unguarded, which rests on {@link TitleKind#maxRenderedLines()} being at least 1, and
     * on only text with words being measured. {@link BalancedWrap#wrap} gives no line exactly for
     * text with no words, because it and {@link String#isBlank} both rest on
     * {@link Character#isWhitespace}, as do {@link String#strip} and the terminators of
     * {@link String#lines}.
     */
    private record MeasuredText(FontMetrics metrics, List<MeasuredLine> lines, boolean clamped) {

        int maxWidthViewPx() {
            return lines.stream().mapToInt(MeasuredLine::widthViewPx).max().orElseThrow();
        }

        int blockHeightViewPx() {
            return TextMeasurement.textBlockHeight(metrics, lines.size());
        }

        int topInkPaddingViewPx() {
            return TextMeasurement.extraInkAbove(lines.getFirst().inkViewPx(), metrics.getAscent());
        }

        int bottomInkPaddingViewPx() {
            return TextMeasurement.extraInkBelow(lines.getLast().inkViewPx(), metrics.getDescent());
        }
    }

    /**
     * Everything {@link #measure} reads: equal keys must produce equal measurements.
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
     * The ink padding keeps a face whose glyphs overshoot the nominal ascent and descent — a deep
     * script descender, say — from being clipped by the component's own bounds.
     */
    Dimension preferredSizeViewPx(Block block) {
        // Settled before measuring: a block of text with no words may have no font to build metrics
        // from.
        if (block.text().isBlank()) {
            return new Dimension(0, 0);
        }

        var measured = measure(block);
        var heightViewPx = kind.topGapViewPx(block.scale())
            + measured.topInkPaddingViewPx()
            + measured.blockHeightViewPx()
            + measured.bottomInkPaddingViewPx();

        return new Dimension(measured.maxWidthViewPx(), heightViewPx);
    }

    /**
     * @param containerWidthViewPx the component's width; each line centers within it, not within the
     *                       wrap width, because the component is as wide as its widest line
     */
    void draw(Graphics2D g2, Block block, int containerWidthViewPx) {
        if (block.text().isBlank()) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            var measured = measure(block);
            var metrics = measured.metrics();
            g2.setFont(metrics.getFont());

            // The overflow color is the whole of the signal that the text runs past what this
            // block draws; there is no alert, and no selection color on a title to take
            // precedence over it.
            g2.setColor(
                measured.clamped()
                    ? ScoreColors.getOverflowColor()
                    : ScoreColors.ELEMENT_COLOR
            );

            var lineHeightViewPx = metrics.getHeight();
            var yViewPx = (float) (kind.topGapViewPx(block.scale()) + measured.topInkPaddingViewPx() + metrics.getAscent());

            for (var line : measured.lines()) {
                g2.drawString(line.text(), line.centeredXViewPx(containerWidthViewPx), yViewPx);
                yViewPx += lineHeightViewPx;
            }
        }
    }

    /**
     * Memoized under {@link MeasureKey}, which holds every input that can vary.
     * <strong>No invalidation hook is needed or wanted:</strong> nothing here can go stale, so
     * do not add a listener to clear it.
     * <p>
     * {@link TitleKind#maxRenderedLines()} is deliberately not in the key because it is fixed for
     * the kind this instance draws.
     */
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
        var wrapped = BalancedWrap.wrap(block.text(), metrics, lineWidth);
        var renderedCount = Math.min(wrapped.size(), kind.maxRenderedLines());
        var lines = wrapped
            .subList(0, renderedCount)
            .stream()
            .map(line -> new MeasuredLine(line, TextMeasurement.requireVisualBounds(line, font)))
            .toList();
        var measured = new MeasuredText(metrics, lines, renderedCount < wrapped.size());

        memo = new Memo(key, measured);

        return measured;
    }
}
