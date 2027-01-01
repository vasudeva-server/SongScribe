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

package songscribe.layout;

import java.util.List;
import java.util.stream.IntStream;

import songscribe.dom.MarginMirroring;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;

/** Where the content and the footer of a song stand on its paper. Page indexes count from 0. */
public record PageGeometry(PageSetup setup, PageFooter footer) {

    /**
     * A rectangle on a page.
     *
     * @param left measured from the left edge of the paper
     * @param top measured down from the top of the paper
     */
    public record Area(Ss left, Ss top, Ss width, Ss height) {}

    /**
     * How far a text can extend past each end of the content area.
     *
     * @param left past the left end
     * @param right past the right end
     */
    public record Reach(Ss left, Ss right) {}

    public PaperSize paper() {
        return setup.paper();
    }

    public Ss lineWidth() {
        return setup.lineWidth();
    }

    /** The distance from the top of the paper to the content. */
    public Ss contentTop() {
        return setup.margins().top();
    }

    public Ss contentHeight() {
        return setup.margins().heightLeftOn(paper());
    }

    /**
     * How far a text that is wider than the line can extend past each end of the content area.
     *
     * @invariant a text that stays within the reach is in the printable area on a page of every side
     * @invariant when the margins are mirrored, the reach is the same past both ends
     * @invariant when they are not mirrored, the reach past each end goes to the side of the printable
     *     area
     */
    public Reach reachPastContent() {
        var margins = setup.margins();
        var left = pastPrintableMargin(margins.left());
        var right = pastPrintableMargin(margins.right());

        if (setup.mirroring() == MarginMirroring.NONE) {
            return new Reach(left, right);
        }

        var smaller = new Ss(Math.min(left.value(), right.value()));

        return new Reach(smaller, smaller);
    }

    private static Ss pastPrintableMargin(Ss margin) {
        return new Ss(margin.value() - PageMargins.PRINTABLE_MARGIN.value());
    }

    /** The part of the paper that a printer can reach. It is the same on every page. */
    public Area printableArea() {
        var margin = PageMargins.PRINTABLE_MARGIN;
        var paper = paper();

        return new Area(
            margin,
            margin,
            new Ss(paper.width().value() - 2 * margin.value()),
            new Ss(paper.height().value() - 2 * margin.value()));
    }

    public Area contentArea(int pageIndex) {
        return new Area(setup.marginsOn(pageIndex).left(), contentTop(), lineWidth(), contentHeight());
    }

    /** One row for each page of a song of {@code pageCount} pages, in page order. */
    public List<PageFooter.Row> footerRows(PageNumbering pageNumbering, int pageCount) {
        var isNumbered = pageNumbering.isShownInSongOf(pageCount);

        return IntStream.range(0, pageCount)
            .mapToObj(pageIndex -> isNumbered
                ? footer.placeWithNumber(setup, pageIndex)
                : footer.placeWithoutNumber(setup, pageIndex))
            .toList();
    }
}
