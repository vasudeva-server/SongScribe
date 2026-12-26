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

import songscribe.layout.DecorationContent;
import songscribe.layout.DecorationLayout.Typeset;
import songscribe.layout.GlyphItem;
import songscribe.layout.TextItem;
import songscribe.util.GraphicsState;

/**
 * Draws the typeset content of every decoration that has one, in the color that is set on the
 * graphics.
 */
final class DecorationContentRenderer {

    private DecorationContentRenderer() {
    }

    static void draw(
        LineInvariants invariants,
        Typeset<? extends DecorationContent> typeset,
        Graphics2D g2) {

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(
                typeset.xSs(), invariants.layoutYToComponentYSs(typeset.ySs()));
            drawAtOrigin(typeset.content(), g2);
        }
    }

    /** The content's top-left corner is at the origin of {@code g2}. */
    static void drawAtOrigin(DecorationContent content, Graphics2D g2) {
        try (var _ = GraphicsState.save(g2)) {
            for (var item : content.items()) {
                switch (item) {
                    case GlyphItem glyphItem -> {
                        var originSs =
                            new Point2D.Double(glyphItem.xSs(), glyphItem.baselineOffsetSs());
                        new ScaledGlyph(glyphItem.glyph(), glyphItem.scale()).draw(g2, originSs);
                    }
                    case TextItem textItem -> {
                        g2.setFont(textItem.scaledFont().awtFont());
                        var baselineYSs = (float) textItem.baselineOffsetSs();
                        g2.drawString(textItem.text(), (float) textItem.xSs(), baselineYSs);
                    }
                }
            }
        }
    }
}
