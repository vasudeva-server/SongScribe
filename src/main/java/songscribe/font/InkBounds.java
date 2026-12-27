/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.font;

import java.awt.geom.Rectangle2D;

/**
 * The extent of the marks of one line of text, relative to the drawing origin, in the unit that the
 * font was sized in. Immutable.
 */
public final class InkBounds {

    private final Rectangle2D extent;

    /**
     * @param extent relative to the drawing origin, with y growing downward
     */
    InkBounds(Rectangle2D extent) {
        this.extent = copyOf(extent);
    }

    private static Rectangle2D copyOf(Rectangle2D rectangle) {
        return new Rectangle2D.Double(
            rectangle.getX(), rectangle.getY(), rectangle.getWidth(), rectangle.getHeight());
    }

    public double width() {
        return extent.getWidth();
    }

    public double height() {
        return extent.getHeight();
    }

    /**
     * @return the distance from the drawing origin to the first mark, negative when the marks start
     *     before the origin
     */
    public double leftBearing() {
        return extent.getX();
    }

    /** @return the distance from the baseline up to the top of the marks */
    public double aboveBaseline() {
        return -extent.getY();
    }

    /** @return the distance from the baseline down to the bottom of the marks */
    public double belowBaseline() {
        return extent.getMaxY();
    }

    /**
     * Script faces such as Sign Painter draw ink past their nominal ascent and descent. In a block
     * of lines only the ink of the first line can be clipped above, and only that of the last below:
     * excess on an interior line bleeds into the inter-line gap.
     *
     * @return how far the ink reaches above {@code ascent}, rounded up to a whole unit because a
     *     fraction left unpadded is clipped, and 0 when it stays within
     */
    public int extraAbove(int ascent) {
        return Math.max(0, (int) Math.ceil(aboveBaseline()) - ascent);
    }

    /**
     * @return how far the ink reaches below {@code descent}, rounded up as for {@link #extraAbove},
     *     and 0 when it stays within
     */
    public int extraBelow(int descent) {
        return Math.max(0, (int) Math.ceil(belowBaseline()) - descent);
    }

    /** @return a new rectangle relative to the drawing origin, with y growing downward */
    public Rectangle2D toRectangle() {
        return copyOf(extent);
    }
}
