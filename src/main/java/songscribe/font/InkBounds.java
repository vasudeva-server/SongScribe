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

import org.jspecify.annotations.Nullable;

/**
 * The extent of the marks of one line of text, relative to the drawing origin, in the unit that the
 * font was sized in. Immutable. Two are equal when their extents are.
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

    /** @return a new rectangle relative to the drawing origin, with y growing downward */
    public Rectangle2D toRectangle() {
        return copyOf(extent);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof InkBounds otherBounds && extent.equals(otherBounds.extent);
    }

    @Override
    public int hashCode() {
        return extent.hashCode();
    }

    @Override
    public String toString() {
        return "InkBounds[" + extent + "]";
    }
}
