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

import songscribe.layout.TextBlock;
import songscribe.util.GraphicsState;

/**
 * Draws the song's attribution block above the right end of the first line's staff. The block
 * can never be selected, hovered or played back, so it always paints in
 * {@link ScoreColors#ELEMENT_COLOR}. */
public final class AttributionRenderer {

    private AttributionRenderer() {
    }

    public static void render(LineInvariants invariants, Graphics2D g2) {
        var typeset = invariants.layoutResult().decorationLayouts().attribution();

        // No layout means the block was never stacked: any line but the first.
        if (typeset == null) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);
            DecorationContentRenderer.draw(invariants, typeset, g2);
        }
    }

    /**
     * The caller supplies the staff-space transform the score view would otherwise establish.
     */
    public static void renderAtOrigin(TextBlock content, Graphics2D g2) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);
            DecorationContentRenderer.drawAtOrigin(content, g2);
        }
    }
}
