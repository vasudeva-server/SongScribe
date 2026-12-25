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

package songscribe.ui.component;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * The point of the score that a zoom keeps at the same place in the viewport.
 * <p>
 * The pointer and the viewport given to a factory are in the score view's coordinates at the old
 * zoom, so an anchor must be made before the zoom is applied.
 */
final class ZoomAnchor {

    private final Point scorePoint;

    private final Point placeInViewport;

    private ZoomAnchor(Point scorePoint, Rectangle viewport) {
        this.scorePoint = scorePoint;
        placeInViewport = new Point(scorePoint.x - viewport.x, scorePoint.y - viewport.y);
    }

    static ZoomAnchor atPointer(Point pointer, Rectangle viewport) {
        return new ZoomAnchor(pointer, viewport);
    }

    /**
     * The point of the score at the viewport's horizontal center and top edge.
     */
    static ZoomAnchor withoutPointer(Rectangle viewport) {
        return new ZoomAnchor(new Point(viewport.x + viewport.width / 2, viewport.y), viewport);
    }

    /**
     * @param zoomRatio   the new zoom divided by the old
     * @param scoreOrigin the origin of the score view in the scrolled panel, after the zoom
     * @param scrollRange the largest scroll position after the zoom, zero in a direction in which the
     *                    whole panel fits in the viewport
     * @return The scroll position at which the anchored point of the score has the same place in the
     *         viewport as before the zoom. Where that is outside the scrollable area, in either
     *         direction, the position is the nearest edge of that area. Rounded to whole pixels.
     */
    Point scrollPositionAfterZoom(double zoomRatio, Point scoreOrigin, Dimension scrollRange) {
        var x = scoreOrigin.x + scorePoint.x * zoomRatio - placeInViewport.x;
        var y = scoreOrigin.y + scorePoint.y * zoomRatio - placeInViewport.y;

        return new Point(
            (int) Math.round(Math.clamp(x, 0, scrollRange.width)),
            (int) Math.round(Math.clamp(y, 0, scrollRange.height))
        );
    }
}
