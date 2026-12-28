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

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.font.TextMeasurement;

/** A block of text set in one font, with one line of the block for each line of the text. */
record TextLines(String text, Font font) {

    double widthViewPx() {
        return TextMeasurement.widestLineAdvance(font, text);
    }

    int heightViewPx() {
        return lineHeightViewPx() * lines().length;
    }

    /**
     * Leaves the font of the block set on {@code g2}.
     *
     * @param firstBaselineViewPx the start of the first line's baseline
     */
    void draw(Point2D.Float firstBaselineViewPx, Graphics2D g2) {
        g2.setFont(font);

        var lineHeightViewPx = lineHeightViewPx();
        var yViewPx = firstBaselineViewPx.y;

        for (var line : lines()) {
            g2.drawString(line, firstBaselineViewPx.x, yViewPx);
            yViewPx += lineHeightViewPx;
        }
    }

    private int lineHeightViewPx() {
        return TextMeasurement.fontMetrics(font).getHeight();
    }

    private String[] lines() {
        return text.split("\n");
    }
}
