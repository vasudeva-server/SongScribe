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
import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.dom.Ss;
import songscribe.font.TextMeasurement;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Component that renders footnotes.
 */
public class FootnotesComponent extends ScoreComponent {

    private static final Ss FOOTNOTES_MIN_MARGIN_TOP_SS = new Ss(5.0);
    private static final double MAX_WIDTH_PERCENTAGE = 2.0 / 3.0;

    public FootnotesComponent(ScoreView scoreView) {
        super(scoreView);
    }

    /** Recomputed per layout so it tracks the current zoom. */
    private int marginTopViewPx() {
        return toViewPx(FOOTNOTES_MIN_MARGIN_TOP_SS).positionPx();
    }

    @Override
    protected void render(Graphics2D g2) {
        var footnotes = getSong().getFootnotes();

        if (footnotes.isEmpty()) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            var font = toViewFont(getFont());
            g2.setFont(font);
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            var metrics = TextMeasurement.fontMetrics(font);

            var textWidthViewPx = TextMeasurement.widestLineAdvance(font, footnotes);
            var xViewPx = calculateRenderXViewPx(textWidthViewPx);
            var yViewPx = (float) (marginTopViewPx() + metrics.getAscent());

            drawTextLines(footnotes, new Point2D.Float(xViewPx, yViewPx), g2);
        }
    }

    private float calculateRenderXViewPx(double textWidthViewPx) {
        // The text width is measured with a zoom-scaled font, so center against the
        // view-scaled (zoomed) line width.
        // A centering bound, not a size: rounding it to a whole pixel would throw away
        // half a pixel of centering, and drawString takes a float anyway.
        var lineWidthViewPx = toViewPx(getSong().getLineWidthSs()).value();
        var maxWidthViewPx = lineWidthViewPx * MAX_WIDTH_PERCENTAGE;
        var cappedWidthViewPx = Math.min(textWidthViewPx, maxWidthViewPx);
        return (float) ((lineWidthViewPx - cappedWidthViewPx) / 2);
    }

    @Override
    public Dimension getPreferredSize() {
        var song = getSong();
        var footnotes = song.getFootnotes();

        if (footnotes.isEmpty()) {
            return new Dimension(0, 0);
        }

        var heightViewPx = marginTopViewPx() + textLinesHeightViewPx(footnotes, toViewFont(getFont()));

        return new Dimension(toViewPx(song.getLineWidthSs()).sizePx(), heightViewPx);
    }
}
