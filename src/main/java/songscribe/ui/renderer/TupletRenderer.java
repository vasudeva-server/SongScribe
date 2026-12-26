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

import songscribe.dom.Tuplet;
import songscribe.engraving.TupletMetrics;
import songscribe.hit.HitTarget;
import songscribe.layout.TupletGeometry;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/** Draws the tuplet marks of a staff line. */
public final class TupletRenderer {

    private TupletRenderer() {
    }

    /** @param g2 scaled to staff spaces */
    public static void render(LineInvariants invariants, Graphics2D g2) {
        for (var entry : invariants.layoutResult().decorationLayouts().tuplets().entrySet()) {
            renderTuplet(invariants, entry.getKey(), entry.getValue(), g2);
        }
    }

    private static void renderTuplet(
        LineInvariants invariants,
        Tuplet tuplet,
        TupletGeometry.BracketFrame bracketFrame,
        Graphics2D g2
    ) {
        var numberOriginSs = bracketFrame.numberOriginSs();

        try (var _ = GraphicsState.save(g2)) {
            // The bracket frame is in layout space.
            g2.translate(0, invariants.middleLineYSs());
            g2.setColor(invariants.highlights().decorationColor(new HitTarget.Tuplet(tuplet)));

            // Each side is a single path so its arm corner joins cleanly.
            for (var armPathSs : bracketFrame.armPathsSs()) {
                GraphicUtils.drawPath(g2, armPathSs, TupletMetrics.BRACKET_STROKE_SS);
            }

            g2.drawGlyphVector(
                bracketFrame.numberGlyphs(), (float) numberOriginSs.getX(), (float) numberOriginSs.getY());
        }
    }
}
