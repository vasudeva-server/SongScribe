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
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

import songscribe.dom.ArticulationInk;
import songscribe.dom.NoteElement;
import songscribe.hit.HitTarget;
import songscribe.layout.LayoutResult;
import songscribe.layout.stacking.NoteAttachedStacker;
import songscribe.smufl.SMuFLGlyph;
import songscribe.util.GraphicsState;

public final class ArticulationRenderer {

    private static final ArticulationRenderer INSTANCE = new ArticulationRenderer();

    private ArticulationRenderer() {
    }

    public static ArticulationRenderer getInstance() {
        return INSTANCE;
    }

    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        NoteElement note,
        Graphics2D g2
    ) {
        var decorationLayouts = frame.decorationLayoutsFor(note, invariants);

        try (var _ = GraphicsState.save(g2)) {
            var side = NoteAttachedStacker.articulationDirection(note);

            for (var articulation : note.getArticulations()) {
                var layout = decorationLayouts.getDecorationLayout(articulation);

                if (layout == null) {
                    continue;
                }

                // Each articulation is selectable on its own, so the color is decided per
                // articulation rather than once for the note. Neither glyph helper sets a
                // color, so this is the only place it can be set. The preview keeps the color
                // that the caller set.
                if (frame instanceof ElementFrame.InLine(var elementIndex)) {
                    g2.setColor(invariants.highlights().decorationColor(
                        new HitTarget.Articulation(note, articulation.getType()), elementIndex));
                }

                switch (articulation.getType().ink()) {
                    case ArticulationInk.Glyphs glyphs ->
                        drawArticulationGlyph(g2, layout, invariants, glyphs.on(side));
                    case ArticulationInk.Outline outline ->
                        drawOutline(g2, layout, invariants, outline.shape());
                }
            }
        }
    }

    private static void drawArticulationGlyph(
        Graphics2D g2,
        LayoutResult.DecorationLayout layout,
        LineInvariants invariants,
        SMuFLGlyph glyph) {

        var componentTopYSs = invariants.layoutYToComponentYSs(layout.ySs());
        var scaled = ScaledGlyph.atDesignSize(glyph);
        var originSs = new Point2D.Double(
            scaled.originXSs(layout.xSs()), scaled.originYSs(componentTopYSs));
        scaled.draw(g2, originSs);
    }

    private static void drawOutline(
        Graphics2D g2,
        LayoutResult.DecorationLayout layout,
        LineInvariants invariants,
        Shape outline
    ) {
        var bounds = outline.getBounds2D();

        var componentTopYSs = invariants.layoutYToComponentYSs(layout.ySs());
        var xSs = layout.xSs() - bounds.getMinX();
        var ySs = componentTopYSs - bounds.getMinY();

        g2.fill(AffineTransform.getTranslateInstance(xSs, ySs).createTransformedShape(outline));
    }
}
