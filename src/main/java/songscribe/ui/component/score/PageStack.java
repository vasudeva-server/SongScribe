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

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocPx;
import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.layout.PageModel;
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

    private static final DocPx PAGE_GAP = new DocPx(16);

    private final int pageCount;

    private final ViewScale viewScale;

    private final int pageWidthViewPx;

    private final int pageHeightViewPx;

    private final int gapViewPx;

    /** @param pageCount at least 1 */
    public PageStack(int pageCount, PageModel.Size pageSize, ViewScale viewScale) {
        this.pageCount = pageCount;
        this.viewScale = viewScale;
        pageWidthViewPx = viewScale.toViewPx(pageSize.pageWidth()).sizePx();
        pageHeightViewPx = viewScale.toViewPx(pageSize.pageHeight()).sizePx();
        gapViewPx = viewScale.toViewPx(PAGE_GAP).positionPx();
    }

    public int pageCount() {
        return pageCount;
    }

    public Dimension pageSize() {
        return new Dimension(pageWidthViewPx, pageHeightViewPx);
    }

    /** The size of all the pages with the gaps between them. */
    public Dimension size() {
        return new Dimension(pageWidthViewPx, pageTop(pageCount - 1) + pageHeightViewPx);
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
        var topInPageViewPx = viewScale.toViewPx(PageModel.getVerticalMargin()).value()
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
        return Math.clamp(Math.floorDiv(y, pagePitch()), 0, pageCount - 1);
    }

    /** @return the part of {@code bounds} on the page; empty when there is none */
    public Rectangle cutToPage(Rectangle bounds, int pageIndex) {
        var cut = bounds.intersection(pageBounds(pageIndex));

        // The intersection of two rectangles that do not meet has a negative size.
        return cut.isEmpty() ? new Rectangle() : cut;
    }
}
