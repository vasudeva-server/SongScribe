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

import songscribe.dom.GlyphAttachment;
import songscribe.layout.DecorationLayout;
import songscribe.util.GraphicsState;

/**
 * Draws the attachments that are one glyph each. Each is selectable on its own, so each takes its
 * own color.
 */
final class GlyphAttachmentRenderer {

    private GlyphAttachmentRenderer() {
    }

    static void render(
        LineInvariants invariants,
        ElementFrame.InLine frame,
        PlacedAttachment<? extends GlyphAttachment, DecorationLayout.Plain> placed,
        Graphics2D g2
    ) {
        var decorationLayout = placed.layout();
        var topYSs = invariants.layoutYToComponentYSs(decorationLayout.ySs());
        var scaled = ScaledGlyph.atDesignSize(placed.attachment().glyph());
        var xSs = scaled.originXSs(decorationLayout.xSs());
        var ySs = scaled.originYSs(topYSs);

        try (var _ = GraphicsState.save(g2)) {
            frame.setPartColor(invariants, placed.hitTarget(), g2);
            scaled.draw(g2, new Point2D.Double(xSs, ySs));
        }
    }
}
