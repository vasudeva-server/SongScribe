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

import songscribe.dom.DynamicAttachment;
import songscribe.layout.LayoutResult.DecorationLayout;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.GraphicsState;

public final class DynamicMarkingRenderer {

    private static final DynamicMarkingRenderer INSTANCE = new DynamicMarkingRenderer();

    private DynamicMarkingRenderer() {
    }

    public static DynamicMarkingRenderer getInstance() {
        return INSTANCE;
    }

    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        PlacedAttachment<DynamicAttachment, DecorationLayout> placed,
        Graphics2D g2
    ) {
        var glyph = placed.attachment().getType().getGlyph();
        var decorationLayout = placed.layout();
        var dynamicTopYSs = RenderingUtils.layoutYToComponentYSs(decorationLayout.ySs(), invariants);
        var dynamicBBox = SMuFLMetadata.bboxSs(glyph);
        // Layout xSs is already centered over the notehead by the stacking calculator
        var xSs = decorationLayout.xSs() - dynamicBBox.leftSs();
        var ySs = RenderingUtils.glyphOriginYFromLayoutTop(dynamicTopYSs, glyph);

        try (var _ = GraphicsState.save(g2)) {
            // The dynamic is selectable on its own, so the color is keyed on the attachment
            // rather than on the note it hangs off.
            g2.setColor(RenderingUtils.decorationColor(
                placed.hitTarget(), placed.element(), invariants, frame));
            RenderingUtils.drawBravuraGlyph(g2, glyph, new Point2D.Double(xSs, ySs));
        }
    }
}
