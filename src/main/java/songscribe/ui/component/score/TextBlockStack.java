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
import java.util.List;

import songscribe.dom.ViewPx;

/**
 * Text blocks one below the other, with one left edge. Each entry takes a whole number of pixels, so
 * a fraction of a pixel in the height of one block does not move the blocks below it off the pixel
 * grid.
 */
record TextBlockStack(List<Entry> entries) implements TextBlockContent {

    record Entry(int marginTopViewPx, TextBlockContent content) {

        private int heightViewPx() {
            return new ViewPx(marginTopViewPx + content.heightViewPx()).sizePx();
        }
    }

    @Override
    public double widthViewPx() {
        return entries.stream().mapToDouble(entry -> entry.content().widthViewPx()).max().orElse(0);
    }

    @Override
    public float heightViewPx() {
        return entries.stream().mapToInt(Entry::heightViewPx).sum();
    }

    @Override
    public void draw(Point2D.Float topLeftViewPx, Graphics2D g2) {
        var entryTopViewPx = topLeftViewPx.y;

        for (var entry : entries) {
            var contentTopViewPx = entryTopViewPx + entry.marginTopViewPx();
            entry.content().draw(new Point2D.Float(topLeftViewPx.x, contentTopViewPx), g2);
            entryTopViewPx += entry.heightViewPx();
        }
    }
}
