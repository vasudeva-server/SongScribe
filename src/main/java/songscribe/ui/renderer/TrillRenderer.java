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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Trill;
import songscribe.hit.HitTarget;
import songscribe.layout.Footprint;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.GraphicsState;

public final class TrillRenderer {

    private static final double TRILL_ADVANCE_WIDTH_SS = SMuFLMetadata.advanceWidthSs(SMuFLGlyph.ORNAMENT_TRILL);

    private static final TrillRenderer INSTANCE = new TrillRenderer();

    private TrillRenderer() {
    }

    public static TrillRenderer getInstance() {
        return INSTANCE;
    }

    public void renderTrillsFromLine(
        Graphics2D g2,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        var layoutResult = invariants.layoutResult();

        for (var entry : layoutResult.decorationLayouts().getDecorationLayoutsByType(Trill.class)) {
            var trill = entry.getKey();
            var layout = entry.getValue();

            var anchorIndex = trill.requireAnchorElementIndex();
            var color = invariants.highlights().decorationColor(new HitTarget.Trill(trill), anchorIndex);
            var trillTopYSs = invariants.layoutYToComponentYSs(layout.ySs());
            var extent = Footprint.spanning(
                layout.xSs() + PreviewShift.shiftSsAt(previewShift, anchorIndex),
                layout.xSs() + layout.widthSs()
                    + PreviewShift.shiftSsAt(previewShift, trill.requireEndElementIndex()));

            new TrillDrawing(g2, trill, extent, trillTopYSs, color).draw();
        }
    }

    /**
     * @param g2     graphics context, with the scale transform applied
     * @param extent the horizontal extent that the trill is drawn over, with offsets applied
     */
    private record TrillDrawing(
        Graphics2D g2,
        Trill trill,
        Footprint extent,
        double trillTopYSs,
        Color color
    ) {

        void draw() {
            var ornament = ScaledGlyph.atDesignSize(SMuFLGlyph.ORNAMENT_TRILL);
            var xSs = ornament.originXSs(extent.xSs());
            var ySs = ornament.originYSs(trillTopYSs);

            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(color);
                ornament.draw(g2, new Point2D.Double(xSs, ySs));

                if (!trill.isSingleNote()) {
                    GlyphRun.startingAt(
                        ScaledGlyph.atDesignSize(SMuFLGlyph.WIGGLE_TRILL_FASTER),
                        new GlyphRun.Span(xSs + TRILL_ADVANCE_WIDTH_SS, extent.rightXSs()),
                        ySs
                    ).draw(g2);
                }
            }
        }
    }
}
