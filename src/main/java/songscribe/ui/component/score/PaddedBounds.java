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

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The bounds of a component that holds ink, and clips none of it unless they were {@linkplain #cutTo cut}.
 *
 * @param boundsViewPx in the coordinates that the ink was given in
 * @param originInBoundsViewPx the origin of the ink, from the top left of the bounds
 */
record PaddedBounds(Rectangle boundsViewPx, Point2D.Double originInBoundsViewPx) {

    /**
     * Covers {@code STROKE_NORMALIZE} grid snapping and glyph hinting, which can nudge ink by up
     * to half a device pixel, and a text baseline that rounds to a whole pixel. Stroke width is
     * <b>geometry, not antialiasing</b>: it belongs in the extent of the ink, and this pad must never
     * be relied on to absorb it.
     */
    private static final int INK_PAD_VIEW_PX = 1;

    /**
     * @param originViewPx the origin that the ink is drawn from, in the coordinates of
     *     {@code inkViewPx}
     */
    static PaddedBounds of(Point2D originViewPx, Rectangle2D inkViewPx) {
        // Round outwards to whole device pixels before padding, so the pad is a true extra
        // pixel rather than part of the rounding.
        var leftViewPx = (int) Math.floor(inkViewPx.getMinX()) - INK_PAD_VIEW_PX;
        var topViewPx = (int) Math.floor(inkViewPx.getMinY()) - INK_PAD_VIEW_PX;
        var rightViewPx = (int) Math.ceil(inkViewPx.getMaxX()) + INK_PAD_VIEW_PX;
        var bottomViewPx = (int) Math.ceil(inkViewPx.getMaxY()) + INK_PAD_VIEW_PX;

        // Derived from the final bounds rather than from the ink, so a paint translate by it
        // carries no rounding error relative to the bounds.
        return new PaddedBounds(
            new Rectangle(leftViewPx, topViewPx, rightViewPx - leftViewPx, bottomViewPx - topViewPx),
            new Point2D.Double(originViewPx.getX() - leftViewPx, originViewPx.getY() - topViewPx));
    }

    /** The ink stays where it is, and the part of it outside {@code cutBoundsViewPx} is clipped. */
    PaddedBounds cutTo(Rectangle cutBoundsViewPx) {
        return new PaddedBounds(
            cutBoundsViewPx,
            new Point2D.Double(
                boundsViewPx.x + originInBoundsViewPx.x - cutBoundsViewPx.x,
                boundsViewPx.y + originInBoundsViewPx.y - cutBoundsViewPx.y));
    }
}
