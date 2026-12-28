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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.function.DoubleSupplier;

import songscribe.font.TextMeasurement;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Abstract base for lyrics components that render centered multi-line text.
 */
public abstract class LyricsComponent extends ScoreComponent {

    private final DoubleSupplier blockLeftViewPx;

    protected LyricsComponent(ScoreView scoreView, DoubleSupplier blockLeftViewPx) {
        super(scoreView);
        this.blockLeftViewPx = blockLeftViewPx;
    }

    protected abstract String getLyrics();

    protected abstract Font getLyricsFont();

    protected abstract int marginTopViewPx();

    public double getTextWidthViewPx() {
        var lyrics = getLyrics();

        if (lyrics.isEmpty()) {
            return 0;
        }

        return textLines(lyrics).widthViewPx();
    }

    private TextLines textLines(String lyrics) {
        return new TextLines(lyrics, toViewFont(getLyricsFont()));
    }

    @Override
    protected void render(Graphics2D g2) {
        var lyrics = getLyrics();

        if (lyrics.isEmpty()) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            var textLines = textLines(lyrics);
            var xViewPx = (float) blockLeftViewPx.getAsDouble();
            var yViewPx = (float) (marginTopViewPx() + TextMeasurement.fontMetrics(textLines.font()).getAscent());

            textLines.draw(new Point2D.Float(xViewPx, yViewPx), g2);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        var lyrics = getLyrics();

        if (lyrics.isEmpty()) {
            return new Dimension(0, 0);
        }

        var heightViewPx = marginTopViewPx() + textLines(lyrics).heightViewPx();

        return new Dimension(toViewPx(getSong().getLineWidthSs()).sizePx(), heightViewPx);
    }
}
