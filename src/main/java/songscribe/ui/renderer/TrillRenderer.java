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

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.dom.Trill;
import songscribe.hit.HitTarget;
import songscribe.layout.DecorationLayout;
import songscribe.layout.TrillGeometry;
import songscribe.smufl.SMuFLGlyph;
import songscribe.util.GraphicsState;

/** Draws the trills of a staff line. */
public final class TrillRenderer {

    private TrillRenderer() {
    }

    public static void render(LineInvariants invariants, Graphics2D g2) {
        var decorationLayouts = invariants.layoutResult().decorationLayouts();

        for (var entry : decorationLayouts.plainsOf(Trill.class)) {
            renderTrill(invariants, entry.getKey(), entry.getValue(), g2);
        }
    }

    private static void renderTrill(
        LineInvariants invariants,
        Trill trill,
        DecorationLayout.Plain layout,
        Graphics2D g2
    ) {
        var color = invariants.highlights().decorationColor(
            new HitTarget.Trill(trill), trill.requireAnchorElementIndex());
        var extent = layout.footprint();

        var ornament = ScaledGlyph.atDesignSize(SMuFLGlyph.ORNAMENT_TRILL);
        var originYSs = ornament.originYSs(invariants.layoutYToComponentYSs(layout.ySs()));

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            ornament.draw(g2, new Point2D.Double(TrillGeometry.signOriginXSs(extent), originYSs));

            if (!trill.isSingleNote()) {
                drawWavyLine(TrillGeometry.wavyLine(extent), originYSs, g2);
            }
        }
    }

    private static void drawWavyLine(TrillGeometry.WavyLine line, double originYSs, Graphics2D g2) {
        var tile = ScaledGlyph.atDesignSize(line.tileGlyph());

        for (var originXSs : line.tileOriginXsSs()) {
            tile.draw(g2, new Point2D.Double(originXSs, originYSs));
        }
    }
}
