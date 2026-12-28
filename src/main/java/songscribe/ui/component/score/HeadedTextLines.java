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

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

/** A block of text with a header above it. */
record HeadedTextLines(TextLines header, TextLines body) implements TextBlockContent {

    private static final float HEADER_GAP_FONT_SIZE_DIVISOR = 4f;

    @Override
    public double widthViewPx() {
        return Math.max(header.widthViewPx(), body.widthViewPx());
    }

    @Override
    public float heightViewPx() {
        return bodyOffsetViewPx() + body.heightViewPx();
    }

    @Override
    public void draw(Point2D.Float topLeftViewPx, Graphics2D g2) {
        header.draw(topLeftViewPx, g2);
        body.draw(new Point2D.Float(topLeftViewPx.x, topLeftViewPx.y + bodyOffsetViewPx()), g2);
    }

    private float bodyOffsetViewPx() {
        return header.heightViewPx() + body.font().getSize2D() / HEADER_GAP_FONT_SIZE_DIVISOR;
    }
}
