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
        ElementFrame.InLine frame,
        PlacedAttachment<DynamicAttachment, DecorationLayout> placed,
        Graphics2D g2
    ) {
        var glyph = placed.attachment().getType().getGlyph();
        var decorationLayout = placed.layout();
        var dynamicTopYSs = invariants.layoutYToComponentYSs(decorationLayout.ySs());
        var scaled = ScaledGlyph.atDesignSize(glyph);
        var xSs = scaled.originXSs(decorationLayout.xSs());
        var ySs = scaled.originYSs(dynamicTopYSs);

        try (var _ = GraphicsState.save(g2)) {
            // The dynamic is selectable on its own, so the color is keyed on the attachment
            // rather than on the note it hangs off.
            g2.setColor(invariants.highlights().decorationColor(
                placed.hitTarget(), frame.elementIndex()));
            scaled.draw(g2, new Point2D.Double(xSs, ySs));
        }
    }
}
