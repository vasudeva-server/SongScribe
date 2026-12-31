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

package songscribe.ui;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.print.PageFormat;
import java.awt.print.Pageable;
import java.awt.print.Paper;
import java.awt.print.Printable;

import songscribe.dom.DocumentScale;
import songscribe.layout.PageModel;
import songscribe.layout.ScorePages;
import songscribe.ui.renderer.PagePainter;
import songscribe.util.GraphicsState;

/**
 * The pages of a song as a print job takes them, at their real size on the paper size that they were
 * made for.
 * <p>
 * The song must not be edited until the last page is printed, because each page is drawn from the live
 * song.
 */
public final class ScorePrintable implements Pageable, Printable {

    private static final double POINTS_PER_DOC_PX =
        DocumentScale.POINTS_PER_INCH / DocumentScale.PIXELS_PER_INCH;

    private final ScorePages pages;

    public ScorePrintable(ScorePages pages) {
        this.pages = pages;
    }

    @Override
    public int getNumberOfPages() {
        return pages.pageCount();
    }

    @Override
    public PageFormat getPageFormat(int pageIndex) {
        var pageSize = pages.pageSize();
        var widthPoints = pageSize.widthInches() * DocumentScale.POINTS_PER_INCH;
        var heightPoints = pageSize.heightInches() * DocumentScale.POINTS_PER_INCH;

        var paper = new Paper();
        paper.setSize(widthPoints, heightPoints);

        // The pages have margins of their own, and the page number stands in one of them.
        paper.setImageableArea(0, 0, widthPoints, heightPoints);

        var pageFormat = new PageFormat();
        pageFormat.setPaper(paper);

        return pageFormat;
    }

    @Override
    public Printable getPrintable(int pageIndex) {
        return this;
    }

    @Override
    public int print(Graphics graphics, PageFormat pageFormat, int pageIndex) {
        if (pageIndex >= pages.pageCount()) {
            return NO_SUCH_PAGE;
        }

        var g2 = (Graphics2D) graphics;

        try (var _ = GraphicsState.save(g2)) {
            g2.scale(POINTS_PER_DOC_PX, POINTS_PER_DOC_PX);
            PagePainter.paint(g2, pages, pageIndex, contentOrigin());
        }

        return PAGE_EXISTS;
    }

    private Point2D.Double contentOrigin() {
        return new Point2D.Double(
            PageModel.getHorizontalMargin(pages.pageSize(), pages.lineWidth()).value(),
            PageModel.getVerticalMargin().value());
    }
}
