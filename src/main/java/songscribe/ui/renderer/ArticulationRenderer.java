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
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

import songscribe.dom.ArticulationInk;
import songscribe.dom.NoteElement;
import songscribe.hit.HitTarget;
import songscribe.layout.stacking.NoteAttachedStacker;
import songscribe.util.GraphicsState;

/**
 * Renders the articulations of a note. Each is selectable on its own, so each takes its own color;
 * those of a previewed note are painted in the color the caller set.
 * <p>
 * The insertion preview is drawn under {@link DisplayList#record}, so nothing here may set a clip or
 * use an operation that {@code record} refuses.
 */
public final class ArticulationRenderer {

    private ArticulationRenderer() {
    }

    public static void render(
        LineInvariants invariants,
        ElementFrame frame,
        NoteElement note,
        Graphics2D g2
    ) {
        var decorationLayouts = frame.decorationLayoutsFor(note, invariants);

        try (var _ = GraphicsState.save(g2)) {
            var side = NoteAttachedStacker.articulationDirection(note);

            for (var articulation : note.getArticulations()) {
                var layout = decorationLayouts.requireDecorationLayout(articulation);

                frame.setPartColor(
                    invariants, new HitTarget.Articulation(note, articulation.getType()), g2);

                var ink = articulation.getType().ink();
                var bounds = ink.boundsSs(side);
                var originSs = new Point2D.Double(
                    layout.xSs() - bounds.leftSs(),
                    invariants.layoutYToComponentYSs(layout.ySs()) - bounds.topSs());

                switch (ink) {
                    case ArticulationInk.Glyphs glyphs ->
                        ScaledGlyph.atDesignSize(glyphs.on(side)).draw(g2, originSs);
                    case ArticulationInk.Outline outline ->
                        g2.fill(AffineTransform.getTranslateInstance(originSs.x, originSs.y)
                            .createTransformedShape(outline.shape()));
                }
            }
        }
    }
}
