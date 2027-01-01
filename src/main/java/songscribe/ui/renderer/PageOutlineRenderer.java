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
import java.awt.Rectangle;

import songscribe.dom.Ss;
import songscribe.layout.PageGeometry;
import songscribe.ui.ViewScale;
import songscribe.util.GraphicsState;

/** Outlines an area of a page, one pixel wide. The outline is around the area, not in it. */
public final class PageOutlineRenderer {

    public record Outline(PageGeometry.Area area, Color color) {}

    private PageOutlineRenderer() {
    }

    /**
     * @param page the whole page with its margins, in view pixels
     * @param g2 has no staff-space transform: its unit is a view pixel
     */
    public static void render(Outline outline, Rectangle page, Graphics2D g2, ViewScale viewScale) {
        var area = outline.area();
        var left = viewScale.toViewPx(area.left()).positionPx();
        var top = viewScale.toViewPx(area.top()).positionPx();
        var right = viewScale.toViewPx(new Ss(area.left().value() + area.width().value())).positionPx();
        var bottom = viewScale.toViewPx(new Ss(area.top().value() + area.height().value())).positionPx();

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(outline.color());

            // drawRect paints one pixel past the width and the height that it is given.
            g2.drawRect(page.x + left - 1, page.y + top - 1, right - left + 1, bottom - top + 1);
        }
    }
}
