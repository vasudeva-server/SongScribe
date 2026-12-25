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

import java.awt.Shape;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * LilyPond's {@code bezier-bow.cc} bow: a cubic curve that is its own mirror image about its middle, with
 * both ends on one baseline. Y increases downward.
 *
 * @param indentSs how far each control point stands inside its end
 * @param riseSs   from the baseline to the two control points, negative for a bow that arches upward.
 *                 The curve itself reaches only {@link #APEX_RISE_FRACTION} of it
 */
public record BezierBow(double startXSs, double endXSs, double baseYSs, double indentSs, double riseSs) {

    /** The part of the rise that the curve reaches at its middle: 3·(1/2)³ for each of the two control points. */
    public static final double APEX_RISE_FRACTION = 0.75;

    /** The Bernstein coefficient of the two interior control points of a cubic. */
    private static final int INTERIOR_COEFFICIENT = 3;

    private static double f01(double x) {
        return 2 / Math.PI * Math.atan(Math.PI * x / 2);
    }

    public static double height(double widthSs, double ratio, double heightLimitSs) {
        return f01(widthSs * ratio / heightLimitSs) * heightLimitSs;
    }

    public static double indent(double widthSs, double heightLimitSs, double maxFraction) {
        var q = 2 * heightLimitSs / maxFraction;

        return 2 * heightLimitSs - q * q * maxFraction / (widthSs + q);
    }

    /** @param t from 0, the start of the curve, to 1, its end; X is not linear in it */
    public double xAtSs(double t) {
        return cubicAt(t, startXSs, startControlXSs(), endControlXSs(), endXSs);
    }

    /** @param t from 0, the start of the curve, to 1, its end */
    public double yAtSs(double t) {
        return cubicAt(t, baseYSs, controlYSs(), controlYSs(), baseYSs);
    }

    private static double cubicAt(double t, double start, double startControl, double endControl, double end) {
        var mt = 1.0 - t;

        return mt * mt * mt * start
            + INTERIOR_COEFFICIENT * mt * mt * t * startControl
            + INTERIOR_COEFFICIENT * mt * t * t * endControl
            + t * t * t * end;
    }

    /** The box of the ends and the control points. It is taller than the curve. */
    public Rectangle2D.Double controlHullSs() {
        var hullSs = new Rectangle2D.Double(startXSs, baseYSs, 0, 0);
        hullSs.add(startControlXSs(), controlYSs());
        hullSs.add(endControlXSs(), controlYSs());
        hullSs.add(endXSs, baseYSs);

        return hullSs;
    }

    /** @param riseDeltaSs in the sign of {@link #riseSs}, so a negative value moves the curve up */
    public BezierBow withRiseShiftedBy(double riseDeltaSs) {
        return new BezierBow(startXSs, endXSs, baseYSs, indentSs, riseSs + riseDeltaSs);
    }

    /**
     * The closed path between this bow with its rise shifted by {@code riseDeltaSs} and by its negative. The two
     * curves share their ends, so the lens tapers to a point at each.
     */
    public Shape lensSs(double riseDeltaSs) {
        var path = new GeneralPath(Path2D.WIND_NON_ZERO, 4);
        path.moveTo(startXSs, baseYSs);
        withRiseShiftedBy(riseDeltaSs).appendForwardTo(path);
        withRiseShiftedBy(-riseDeltaSs).appendReversedTo(path);
        path.closePath();

        return path;
    }

    private void appendForwardTo(Path2D path) {
        path.curveTo(startControlXSs(), controlYSs(), endControlXSs(), controlYSs(), endXSs, baseYSs);
    }

    private void appendReversedTo(Path2D path) {
        path.curveTo(endControlXSs(), controlYSs(), startControlXSs(), controlYSs(), startXSs, baseYSs);
    }

    private double startControlXSs() {
        return startXSs + indentSs;
    }

    private double endControlXSs() {
        return endXSs - indentSs;
    }

    private double controlYSs() {
        return baseYSs + riseSs;
    }
}
