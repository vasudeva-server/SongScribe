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

import songscribe.dom.Hairpin;
import songscribe.engraving.HairpinMetrics;
import songscribe.hit.HitTarget;
import songscribe.layout.DecorationLayout;
import songscribe.shape.HairpinShape;
import songscribe.util.GraphicsState;

/** Draws the hairpins of a staff line. */
public final class HairpinRenderer {

    // CAP_ROUND is intentional: its cap extends past the endpoint, so both lines overlap at the
    // narrow tip and fill it solidly. GraphicUtils.drawRoundedLine keeps ends within endpoints,
    // which leaves the tip visually unclosed.
    private static final BasicStroke HAIRPIN_STROKE = new BasicStroke(
        (float) HairpinMetrics.STROKE_SS,
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND
    );

    private HairpinRenderer() {
    }

    /** @param g2 scaled to staff spaces */
    public static void render(LineInvariants invariants, Graphics2D g2) {
        var decorationLayouts = invariants.layoutResult().decorationLayouts();

        for (var entry : decorationLayouts.plainsOf(Hairpin.class)) {
            renderHairpin(invariants, entry.getKey(), entry.getValue(), g2);
        }
    }

    private static void renderHairpin(
        LineInvariants invariants,
        Hairpin hairpin,
        DecorationLayout.Plain layout,
        Graphics2D g2
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(invariants.highlights().decorationColor(new HitTarget.Hairpin(hairpin)));
            g2.setStroke(HAIRPIN_STROKE);
            // The layout's box is in layout space.
            g2.translate(0, invariants.middleLineYSs());

            for (var line : HairpinShape.lines(layout.inkRectSs(), hairpin.getKind().closedTip())) {
                g2.draw(line);
            }
        }
    }
}
