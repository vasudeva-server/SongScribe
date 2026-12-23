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

import java.awt.Color;
import java.awt.Graphics2D;

import songscribe.layout.DecorationContent;
import songscribe.layout.GlyphItem;
import songscribe.layout.TextItem;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.COLOR;
import static songscribe.util.GraphicsState.Property.FONT;

/** Draws the typeset content of every decoration that has one. */
final class DecorationContentRenderer {

    private DecorationContentRenderer() {
    }

    /**
     * @param xSs the content's left edge
     * @param ySs the content's top edge
     */
    static void draw(
        Graphics2D g2,
        DecorationContent content,
        double xSs,
        double ySs,
        Color color) {

        try (var _ = GraphicsState.save(g2, COLOR, FONT)) {
            g2.setColor(color);

            for (var item : content.items()) {
                var text = switch (item) {
                    case GlyphItem glyphItem -> {
                        g2.setFont(RenderingUtils.musicFontAt(glyphItem.scale()));
                        yield glyphItem.glyph().asString();
                    }
                    case TextItem textItem -> {
                        g2.setFont(textItem.scaledFont().awtFont());
                        yield textItem.text();
                    }
                };

                g2.drawString(
                    text, (float) (xSs + item.xSs()), (float) (ySs + item.baselineOffsetSs()));
            }
        }
    }
}
