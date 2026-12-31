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
import java.awt.geom.Rectangle2D;

import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.font.PageFont;
import songscribe.font.TextMeasurement;
import songscribe.layout.PageModel;
import songscribe.ui.OutputScale;
import songscribe.util.GraphicsState;

/** Draws the number of a page in the middle of its bottom margin. The first page shows no number. */
public final class PageNumberRenderer {

    private PageNumberRenderer() {
    }

    /**
     * @param pageIndex counts from 0
     * @param page the whole page with its margins, in output pixels of {@code scale}
     * @param g2 has no staff-space transform: its unit is an output pixel of {@code scale}
     */
    public static void render(int pageIndex, Rectangle2D page, Graphics2D g2, OutputScale scale) {
        if (pageIndex == 0) {
            return;
        }

        var text = String.valueOf(PageModel.pageNumber(pageIndex));
        var documentFont = PageFont.PAGE_NUMBER.font();
        var inkDocPx = TextMeasurement.inkBounds(text, documentFont);
        var pxPerSs = scale.pxPerSs();
        var leftFromCenterSs = -DocumentScale.pxToSs(inkDocPx.width() / 2 + inkDocPx.leftBearing());
        var baselineFromInkCenterSs =
            DocumentScale.pxToSs((inkDocPx.aboveBaseline() - inkDocPx.belowBaseline()) / 2);
        var marginCenterSs =
            page.getHeight() / pxPerSs - DocumentScale.toSs(PageModel.getVerticalMargin()).value() / 2;

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);
            g2.setFont(scale.toOutputFont(documentFont));
            g2.drawString(
                text,
                (float) (page.getCenterX() + leftFromCenterSs * pxPerSs),
                (float) (page.getY() + scale.textPosition(new Ss(marginCenterSs + baselineFromInkCenterSs))));
        }
    }
}
