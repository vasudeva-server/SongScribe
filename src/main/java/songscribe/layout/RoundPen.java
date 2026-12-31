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

package songscribe.layout;

import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.Area;

import songscribe.util.RenderingQuality;

/**
 * A pen that rounds the corners of a filled shape, as LilyPond's round pen does.
 *
 * <p>The ink is one shape, to fill, and not an interior to fill and then stroke.
 * {@link RenderingQuality#apply} sets {@code VALUE_STROKE_NORMALIZE}, and Java2D then moves a stroked path
 * to the device pixel grid but not a filled one, so a shape that is filled and then stroked changes its
 * thickness with its position on the screen.
 */
final class RoundPen {

    private final double diameterSs;
    private final BasicStroke stroke;

    RoundPen(double diameterSs) {
        this.diameterSs = diameterSs;
        stroke = new BasicStroke((float) diameterSs, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** @return how far the ink of {@link #inkOf} reaches outside the interior: half the diameter of the pen */
    double reachSs() {
        return diameterSs / 2;
    }

    /** @return {@code interior} and the ink of the pen along its edge, which goes {@link #reachSs} outside it */
    Shape inkOf(Shape interior) {
        var ink = new Area(interior);
        ink.add(new Area(stroke.createStrokedShape(interior)));

        return ink;
    }
}
