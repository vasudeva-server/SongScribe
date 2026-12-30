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

import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The outline of a glissando turned back to level.
 *
 * @param boundsSs   the bounds of the outline, with the first attachment point at the origin and the
 *                   second one on the positive x axis
 * @param distanceSs between the two attachment points
 */
record GlissandoBounds(Rectangle2D boundsSs, double distanceSs) {

    /** The note that a glissando leaves, and the note that it leads to. */
    record JoinedNotes(SlideLayout.SlideNote first, SlideLayout.SlideNote second) {}

    static GlissandoBounds of(SlideLayout.Glissando glissando, JoinedNotes notes) {
        var first = notes.first();
        var second = notes.second();
        var from = new Point2D.Double(first.inkExtent().rightXSs(), first.centerYSs());
        var to = new Point2D.Double(second.inkExtent().xSs(), second.centerYSs());
        var toLevel = AffineTransform.getRotateInstance(-Math.atan2(to.y - from.y, to.x - from.x));
        toLevel.translate(-from.x, -from.y);

        return new GlissandoBounds(
            new Path2D.Double(glissando.inkOutlineSs(), toLevel).getBounds2D(), from.distance(to));
    }

    double firstGapSs() {
        return boundsSs.getMinX();
    }

    double secondGapSs() {
        return distanceSs - boundsSs.getMaxX();
    }

    double widthSs() {
        return boundsSs.getWidth();
    }
}
