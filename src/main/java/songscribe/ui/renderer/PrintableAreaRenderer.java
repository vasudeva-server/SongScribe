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
import java.awt.Rectangle;

import songscribe.dom.DocumentScale;
import songscribe.layout.PageModel;
import songscribe.ui.ViewScale;
import songscribe.util.GraphicsState;

/** Outlines the area of a page that a printer can reach. The outline is around the area, not in it. */
public final class PrintableAreaRenderer {

    private PrintableAreaRenderer() {
    }

    /**
     * @param page the whole page with its margins, in view pixels
     * @param g2 has no staff-space transform: its unit is a view pixel
     */
    public static void render(Rectangle page, Graphics2D g2, ViewScale viewScale) {
        var marginViewPx = viewScale.toViewPx(DocumentScale.toSs(PageModel.getPrintableMargin())).positionPx();
        var area = new Rectangle(page);
        area.grow(-marginViewPx, -marginViewPx);

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.PRINTABLE_AREA_COLOR);

            // drawRect paints one pixel past the width and the height that it is given.
            g2.drawRect(area.x - 1, area.y - 1, area.width + 1, area.height + 1);
        }
    }
}
