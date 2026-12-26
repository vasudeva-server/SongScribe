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
import java.awt.font.GlyphVector;
import java.awt.geom.Line2D;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.engraving.LyricMetrics;
import songscribe.layout.Footprint;
import songscribe.util.GraphicsState;

/**
 * Draws the hyphens and the melisma lines of one line of music. Each takes its own color, not the one
 * that is set on the graphics.
 */
public final class LyricConnectorRenderer {

    private static final BasicStroke EXTENDER_STROKE = new BasicStroke(
        (float) LyricMetrics.EXTENDER_STROKE_SS,
        BasicStroke.CAP_BUTT,
        BasicStroke.JOIN_MITER);

    private LyricConnectorRenderer() {
    }

    public static void render(LineInvariants invariants, Graphics2D g2) {
        var layoutResult = invariants.layoutResult();
        var lyricFontMetrics = invariants.lyricFontMetrics();
        var lyricWidths = lyricFontMetrics.widths();
        var hyphen = lyricFontMetrics.hyphenGlyphVector();
        var script = layoutResult.script();
        var ySs = layoutResult.lyricBaselineYSsInLine();
        var previewEndXSs = hyphenChainPreviewEndXSs(invariants);

        try (var _ = GraphicsState.save(g2)) {
            g2.setStroke(EXTENDER_STROKE);

            for (var connector : layoutResult.getLyricConnectors()) {
                g2.setColor(invariants.highlights().getLyricConnectorColor(connector.anchor(), script));

                var extent = connector.extent();
                var startXSs = extent.xSs();

                switch (connector.kind()) {
                    case HYPHEN -> drawHyphens(hyphen, lyricWidths.spreadHyphenXSs(extent), ySs, g2);

                    case DANGLING_HYPHEN -> {
                        // While the lyric editor is open past the syllable that opened this chain, engrave
                        // the chain up to the edited element instead of parking a single hyphen in the first
                        // gap, so the chain visibly grows as the user hyphenates their way along the line.
                        var hyphenXSs = previewEndXSs != null && previewEndXSs > startXSs
                            ? lyricWidths.spreadHyphenXSs(Footprint.spanning(startXSs, previewEndXSs))
                            : List.of(lyricWidths.centeredHyphenXSs(extent));
                        drawHyphens(hyphen, hyphenXSs, ySs, g2);
                    }

                    case EXTENDER -> g2.draw(new Line2D.Double(startXSs, ySs, extent.rightXSs(), ySs));
                }
            }
        }
    }

    /**
     * @return the left edge of the edited element's column, or {@code null} when no editor holds a
     *     syllable of the drawn script or its element is not on this line
     */
    private static @Nullable Double hyphenChainPreviewEndXSs(LineInvariants invariants) {
        var editedElement = invariants.editedLyricElement();

        if (editedElement == null) {
            return null;
        }

        var editedColumn = invariants.layoutResult().getElementColumn(editedElement);

        return editedColumn == null ? null : editedColumn.getLeftEdgeXSs();
    }

    private static void drawHyphens(GlyphVector hyphen, List<Double> xSs, double baselineYSs, Graphics2D g2) {
        for (var xPositionSs : xSs) {
            g2.drawGlyphVector(hyphen, xPositionSs.floatValue(), (float) baselineYSs);
        }
    }
}
