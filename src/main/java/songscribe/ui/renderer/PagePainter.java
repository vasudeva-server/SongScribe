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
import java.awt.geom.Rectangle2D;

import songscribe.dom.Ss;
import songscribe.layout.LyricFontMetrics;
import songscribe.layout.ScorePages;
import songscribe.layout.ScorePages.Content;
import songscribe.layout.ScorePages.Placement;
import songscribe.ui.PaperScale;
import songscribe.util.RenderingQuality;

/**
 * Draws one page of a song on paper, with nothing highlighted.
 * <p>
 * The lines must be as they were when the pages were made: an edit since then gives a page that
 * differs from its layout.
 */
public final class PagePainter {

    private static final PaperScale SCALE = new PaperScale();

    private PagePainter() {
    }

    /**
     * @param g2 in document pixels, with its origin at the top left corner of the paper
     * @param pageIndex counts from 0
     */
    public static void paint(Graphics2D g2, ScorePages pages, int pageIndex) {
        var geometry = pages.geometry();
        var paper = geometry.paper();
        var page = new Rectangle2D.Double(0, 0, toDocPx(paper.width()), toDocPx(paper.height()));
        var content = geometry.contentArea(pageIndex);
        var pageGraphics = (Graphics2D) g2.create();

        try {
            RenderingQuality.apply(pageGraphics);
            pageGraphics.clip(page);
            var footer = new PageFooterRenderer.Footer(
                pages.footerRowOn(pageIndex), PageFooterRenderer.CopyrightLine.SHOWN);
            PageFooterRenderer.render(footer, page, pageGraphics, SCALE);
            pageGraphics.translate(toDocPx(content.left()), toDocPx(content.top()));

            for (var placement : pages.placementsOn(pageIndex)) {
                switch (placement.content()) {
                    case Content.StaffLine staffLine ->
                        paintLine(pageGraphics, placement, staffLine, pages.lyricFontMetrics());
                    case Content.Text text -> {
                        var topLeft = new Point2D.Double(
                            toDocPx(placement.left()), toDocPx(placement.top()));
                        MeasuredTextRenderer.render(text, pageGraphics, topLeft, SCALE);
                    }
                }
            }
        } finally {
            pageGraphics.dispose();
        }
    }

    private static double toDocPx(Ss ss) {
        return SCALE.textPosition(ss);
    }

    private static void paintLine(
        Graphics2D pageGraphics,
        Placement<?> placement,
        Content.StaffLine staffLine,
        LyricFontMetrics lyricFontMetrics
    ) {
        var layout = staffLine.layout();
        var invariants = new LineInvariants(
            LineHighlights.none(layout.line()),
            MiddleLine.of(layout),
            layout,
            staffLine.fit(),
            lyricFontMetrics,
            SCALE,
            null,
            LineInvariants.EditingMarks.HIDDEN);
        var lineGraphics = (Graphics2D) pageGraphics.create();

        try {
            lineGraphics.translate(toDocPx(placement.left()), toDocPx(placement.top()));
            lineGraphics.scale(SCALE.pxPerSs(), SCALE.pxPerSs());

            // The content past the end of the staff is not to be shown.
            lineGraphics.clip(
                new Rectangle2D.Double(0, 0, placement.width().value(), placement.height().value()));
            LineContentRenderer.render(invariants, lineGraphics);
        } finally {
            lineGraphics.dispose();
        }
    }
}
