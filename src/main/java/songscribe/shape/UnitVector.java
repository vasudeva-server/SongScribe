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

package songscribe.shape;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

/**
 * A direction on the screen, with Y downward: a positive sine points down.
 */
public final class UnitVector {

    /** To the right. */
    public static final UnitVector LEVEL = new UnitVector(1, 0);

    private final double cosine;
    private final double sine;

    private UnitVector(double cosine, double sine) {
        this.cosine = cosine;
        this.sine = sine;
    }

    /** @param line from its first point to its second, which must differ */
    public static UnitVector along(Line2D line) {
        var deltaX = line.getX2() - line.getX1();
        var deltaY = line.getY2() - line.getY1();
        var length = Math.hypot(deltaX, deltaY);

        return new UnitVector(deltaX / length, deltaY / length);
    }

    public double cosine() {
        return cosine;
    }

    public double sine() {
        return sine;
    }

    public Point2D.Double pointFrom(Point2D.Double origin, double distanceSs) {
        return new Point2D.Double(
            origin.x + cosine * distanceSs,
            origin.y + sine * distanceSs);
    }
}
