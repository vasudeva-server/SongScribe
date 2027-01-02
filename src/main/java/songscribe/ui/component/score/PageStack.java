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

package songscribe.ui.component.score;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.layout.PageFooter;
import songscribe.layout.PageGeometry;
import songscribe.ui.FlatLafKey;
import songscribe.ui.ViewScale;
import songscribe.ui.component.ScoreView;

/**
 * Where the pages of a song are on the screen: one below the other, with a gap between each two.
 * Immutable. Every coordinate is a whole view pixel in the coordinates of {@link ScoreView}, and page
 * indexes count from 0.
 * <p>
 * Do not multiply a page index by a page height anywhere else: a second rounding can put the top of a
 * page on another pixel.
 */
public final class PageStack {

    private final List<PageFooter.Row> footerRows;

    private final PageGeometry geometry;

    private final ViewScale viewScale;

    private final int pageWidthViewPx;

    private final int pageHeightViewPx;

    private final int gapViewPx;

    /** @param footerRows one for each page, in page order; at least one */
    public PageStack(List<PageFooter.Row> footerRows, PageGeometry geometry, ViewScale viewScale) {
        this.footerRows = List.copyOf(footerRows);
        this.geometry = geometry;
        this.viewScale = viewScale;
        var paper = geometry.paper();
        pageWidthViewPx = viewScale.toViewPx(paper.width()).sizePx();
        pageHeightViewPx = viewScale.toViewPx(paper.height()).sizePx();
        gapViewPx = FlatLafKey.SCORE_PAGE_GAP.get();
    }

    PageStack at(ViewScale otherScale) {
        return new PageStack(footerRows, geometry, otherScale);
    }

    /** The height of the gap between two pages. It is the same at every zoom. */
    public int gap() {
        return gapViewPx;
    }

    public int pageCount() {
        return footerRows.size();
    }

    public PageFooter.Row footerRowOn(int pageIndex) {
        return footerRows.get(pageIndex);
    }

    public PageGeometry geometry() {
        return geometry;
    }

    public Dimension pageSize() {
        return new Dimension(pageWidthViewPx, pageHeightViewPx);
    }

    /** The size of all the pages with the gaps between them. */
    public Dimension size() {
        return new Dimension(pageWidthViewPx, pageTop(pageCount() - 1) + pageHeightViewPx);
    }

    private int pagePitch() {
        return pageHeightViewPx + gapViewPx;
    }

    private int pageTop(int pageIndex) {
        return pageIndex * pagePitch();
    }

    public Rectangle pageBounds(int pageIndex) {
        return new Rectangle(0, pageTop(pageIndex), pageWidthViewPx, pageHeightViewPx);
    }

    /** @param top measured down from the top of the content area of the page */
    public int contentY(int pageIndex, Ss top) {
        var topInPageViewPx = viewScale.toViewPx(geometry.contentTop()).value()
            + viewScale.toViewPx(top).value();

        return pageTop(pageIndex) + new ViewPx(topInPageViewPx).positionPx();
    }

    /** @return the index of the page that holds the point, or {@code null} in a gap and outside the stack */
    public @Nullable Integer pageAt(Point point) {
        var pageIndex = pageNearestTo(point.y);

        return pageBounds(pageIndex).contains(point) ? pageIndex : null;
    }

    /**
     * @return the index of a page for every Y: in a gap, the page above it; above the stack, the first
     *     page; below the stack, the last page
     */
    public int pageNearestTo(int y) {
        return Math.clamp(Math.floorDiv(y, pagePitch()), 0, pageCount() - 1);
    }

    /**
     * @param zoomed the same pages at another zoom
     * @return where {@code zoomed} has what is at {@code point} in this stack
     * @invariant a point on a page keeps its place on the paper
     * @invariant a point in a gap, or above or below the stack, keeps its distance in pixels from the
     *     page that {@link #pageNearestTo} gives
     */
    public Point2D placeIn(PageStack zoomed, Point point) {
        var zoomRatio = zoomed.viewScale.getZoomPercent().ratioTo(viewScale.getZoomPercent());
        var pageIndex = pageNearestTo(point.y);
        var yFromPageTop = point.y - pageTop(pageIndex);
        var yOnPaper = Math.clamp(yFromPageTop, 0, pageHeightViewPx);
        var yPastPaper = yFromPageTop - yOnPaper;

        return new Point2D.Double(
            point.x * zoomRatio, zoomed.pageTop(pageIndex) + yOnPaper * zoomRatio + yPastPaper);
    }

    /** @return the part of {@code bounds} on the page; empty when there is none */
    public Rectangle cutToPage(Rectangle bounds, int pageIndex) {
        var cut = bounds.intersection(pageBounds(pageIndex));

        // The intersection of two rectangles that do not meet has a negative size.
        return cut.isEmpty() ? new Rectangle() : cut;
    }
}
