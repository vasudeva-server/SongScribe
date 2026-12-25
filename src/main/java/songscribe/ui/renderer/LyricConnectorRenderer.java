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

package songscribe.ui.renderer;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;

import org.jspecify.annotations.Nullable;

import songscribe.layout.Footprint;
import songscribe.layout.LyricFontMetrics;
import songscribe.util.GraphicsState;

/**
 * Hyphens mark syllable division only; extenders mark duration only (Gould/Ross).
 */
public final class LyricConnectorRenderer {

    private static final double EXTENDER_STROKE_WIDTH_SS = 0.1045;

    private static final BasicStroke EXTENDER_STROKE = new BasicStroke(
        (float) EXTENDER_STROKE_WIDTH_SS,
        BasicStroke.CAP_BUTT,
        BasicStroke.JOIN_MITER);

    private static final LyricConnectorRenderer INSTANCE = new LyricConnectorRenderer();

    private record HyphenSpan(Footprint extent, double baselineYSs) {
    }

    private LyricConnectorRenderer() {
    }

    public static LyricConnectorRenderer getInstance() {
        return INSTANCE;
    }

    public void render(Graphics2D g2, LineInvariants invariants) {
        var layoutResult = invariants.layoutResult();
        var connectors = layoutResult.getLyricConnectors();

        if (connectors.isEmpty()) {
            return;
        }

        var lyricFontMetrics = invariants.lyricFontMetrics();
        var chainPreviewEndXSs = hyphenChainPreviewEndXSs(invariants);
        var script = layoutResult.script();
        var editedLyric = invariants.editedLyric();
        var editedScript = editedLyric == null ? null : editedLyric.script();
        var ySs = layoutResult.lyricBaselineYSsInLine();

        try (var _ = GraphicsState.save(g2)) {
            g2.setStroke(EXTENDER_STROKE);

            for (var connector : connectors) {
                g2.setColor(invariants.highlights().getLyricConnectorColor(connector.anchor(), script));

                var extent = connector.extent();
                var startXSs = extent.xSs();

                switch (connector.kind()) {
                    case HYPHEN -> drawHyphens(g2, new HyphenSpan(extent, ySs), lyricFontMetrics);

                    case DANGLING_HYPHEN -> {
                        // While the lyric editor is open past the syllable that opened this chain, engrave
                        // the chain up to the edited element instead of parking a single hyphen in the first
                        // gap, so the chain visibly grows as the user hyphenates their way along the line.
                        if (script == editedScript
                            && chainPreviewEndXSs != null
                            && chainPreviewEndXSs > startXSs) {

                            var previewSpan = new HyphenSpan(
                                Footprint.spanning(startXSs, chainPreviewEndXSs), ySs);
                            drawHyphens(g2, previewSpan, lyricFontMetrics);
                        } else {
                            drawSingleCenteredHyphen(g2, new HyphenSpan(extent, ySs), lyricFontMetrics);
                        }
                    }

                    case EXTENDER, DANGLING_EXTENDER ->
                        g2.draw(new Line2D.Double(startXSs, ySs, extent.rightXSs(), ySs));
                }
            }
        }
    }

    /**
     * @return the left edge of the edited element's column, or {@code null} when no editor is open or the
     *     edited element is not on this line
     */
    private static @Nullable Double hyphenChainPreviewEndXSs(LineInvariants invariants) {
        var editedLyric = invariants.editedLyric();

        if (editedLyric == null) {
            return null;
        }

        var editedColumn = invariants.layoutResult().getElementColumn(editedLyric.element());

        return editedColumn == null ? null : editedColumn.getLeftEdgeXSs();
    }

    private static void drawHyphens(Graphics2D g2, HyphenSpan span, LyricFontMetrics metrics) {
        var gapSs = span.extent().widthSs();
        var preferredCellWidthSs = metrics.widths().hyphenCellWidthSs();
        var count = (int) Math.floor(gapSs / preferredCellWidthSs);

        if (count <= 1) {
            drawSingleCenteredHyphen(g2, span, metrics);
            return;
        }

        var hyphenGv = metrics.hyphenGlyphVector();
        var hyphenWidthSs = metrics.widths().hyphenWidthSs();
        var offsetSs = (gapSs - count * preferredCellWidthSs) / 2.0;
        var baselineYSs = (float) span.baselineYSs();

        for (var i = 0; i < count; i++) {
            var cellCenterXSs = span.extent().xSs() + offsetSs + (i + 0.5) * preferredCellWidthSs;
            g2.drawGlyphVector(hyphenGv, (float) (cellCenterXSs - hyphenWidthSs / 2.0), baselineYSs);
        }
    }

    private static void drawSingleCenteredHyphen(Graphics2D g2, HyphenSpan span, LyricFontMetrics metrics) {
        var extent = span.extent();
        var centerXSs = (extent.xSs() + extent.rightXSs()) / 2.0;
        g2.drawGlyphVector(
            metrics.hyphenGlyphVector(),
            (float) (centerXSs - metrics.widths().hyphenWidthSs() / 2.0),
            (float) span.baselineYSs());
    }
}
