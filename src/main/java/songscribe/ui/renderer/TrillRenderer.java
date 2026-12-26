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

    /** @param g2 scaled to staff spaces */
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
        var xSs = ornament.originXSs(extent.xSs());
        var ySs = ornament.originYSs(invariants.layoutYToComponentYSs(layout.ySs()));

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            ornament.draw(g2, new Point2D.Double(xSs, ySs));

            if (!trill.isSingleNote()) {
                new GlyphRun(
                    ScaledGlyph.atDesignSize(SMuFLGlyph.WIGGLE_TRILL_FASTER),
                    TrillGeometry.wavyLine(extent),
                    ySs
                ).draw(g2);
            }
        }
    }
}
