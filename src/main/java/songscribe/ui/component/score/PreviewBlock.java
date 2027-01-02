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

package songscribe.ui.component.score;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import songscribe.dom.Ss;
import songscribe.ui.ViewScale;

/** The size of what a preview draws, which it shows at {@link ViewScale#NATURAL}. */
record PreviewBlock(Ss width, Ss height) {

    Rectangle2D.Double boundsAt(Point2D.Double topLeftViewPx) {
        return new Rectangle2D.Double(
            topLeftViewPx.x,
            topLeftViewPx.y,
            ViewScale.NATURAL.toViewPx(width).value(),
            ViewScale.NATURAL.toViewPx(height).value());
    }

    /** The bounds of a component that holds only this block, whose origin is its top left corner. */
    PaddedBounds paddedBounds() {
        var origin = new Point2D.Double();

        return PaddedBounds.of(origin, boundsAt(origin));
    }
}
