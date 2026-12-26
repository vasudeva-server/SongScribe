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

import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.BracketRange;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/** Draws the endings of a staff line. */
public final class EndingRenderer {

    private EndingRenderer() {
    }

    public static void render(LineInvariants invariants, Graphics2D g2) {
        for (var entry : invariants.layoutResult().decorationLayouts().endings().entrySet()) {
            var volta = entry.getValue();

            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(invariants.highlights().decorationColor(new HitTarget.Ending(entry.getKey())));
                invariants.translateToLayoutSpace(g2);
                // A bracket's path and label origin have the Y of the arm's path as zero.
                g2.translate(0, volta.armPathYSs());

                for (var slot : BracketRange.Slot.values()) {
                    drawBracket(volta.brackets().get(slot), slot, g2);
                }
            }
        }
    }

    private static void drawBracket(BracketRange bracket, BracketRange.Slot slot, Graphics2D g2) {
        GraphicUtils.drawPath(g2, bracket.pathSs(), EngravingConstants.VOLTA_BRACKET_SS);

        var labelOriginSs = bracket.labelOriginSs(slot);
        g2.drawGlyphVector(slot.labelGlyphs(), (float) labelOriginSs.getX(), (float) labelOriginSs.getY());
    }
}
