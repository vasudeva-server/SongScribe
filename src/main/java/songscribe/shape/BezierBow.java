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
 */
public final class BezierBow {

    /** The part of the rise that the curve reaches at its middle. */
    // At the middle, each of the two control points weighs 3·(1/2)³.
    public static final double APEX_RISE_FRACTION = 0.75;

    private final Baseline baseline;
    private final double indentSs;
    private final double riseSs;

    private BezierBow(Baseline baseline, double indentSs, double riseSs) {
        this.baseline = baseline;
        this.indentSs = indentSs;
        this.riseSs = riseSs;
    }

    /** The horizontal line between the two ends of a bow. Its width is more than zero. */
    public record Baseline(double startXSs, double endXSs, double ySs) {

        public Baseline {
            if (endXSs <= startXSs) {
                throw new IllegalArgumentException("no width from " + startXSs + " to " + endXSs);
            }
        }

        private double widthSs() {
            return endXSs - startXSs;
        }
    }

    /**
     * The law by which LilyPond's {@code slur_shape} grows a bow with its width. Each value is more than zero.
     *
     * @param heightLimitSs {@code h_inf}, the height that a wide bow approaches. The indent of a wide bow
     *                      approaches twice this value.
     * @param heightRatio   {@code r_0}, the height of a narrow bow as a part of its width
     */
    public record SlurShape(double heightLimitSs, double heightRatio) {

        /**
         * {@code max_fraction} of LilyPond's {@code bezier-bow.cc}: the indent of a narrow bow as a part of its
         * width.
         */
        private static final double MAX_INDENT_FRACTION = 1.0 / 3.1;

        private double heightSs(double widthSs) {
            var x = widthSs * heightRatio / heightLimitSs;

            return 2 / Math.PI * Math.atan(Math.PI * x / 2) * heightLimitSs;
        }

        private double indentSs(double widthSs) {
            var q = 2 * heightLimitSs / MAX_INDENT_FRACTION;

            return 2 * heightLimitSs - q * q * MAX_INDENT_FRACTION / (widthSs + q);
        }
    }

    /** @return a bow that hangs below its baseline, with the rise and the indent that {@code shape} gives its width */
    public static BezierBow shapedBy(Baseline baseline, SlurShape shape) {
        var widthSs = baseline.widthSs();

        return new BezierBow(baseline, shape.indentSs(widthSs), shape.heightSs(widthSs));
    }

    /** @param riseSs as {@link #riseSs()} gives it */
    public BezierBow withRiseSs(double riseSs) {
        return new BezierBow(baseline, indentSs, riseSs);
    }

    /** @param riseDeltaSs in the sign of {@link #riseSs()}, so a negative value moves the curve up */
    public BezierBow withRiseShiftedBy(double riseDeltaSs) {
        return withRiseSs(riseSs + riseDeltaSs);
    }

    public double startXSs() {
        return baseline.startXSs();
    }

    public double endXSs() {
        return baseline.endXSs();
    }

    public double widthSs() {
        return baseline.widthSs();
    }

    public double baseYSs() {
        return baseline.ySs();
    }

    /**
     * From the baseline to the two control points, negative for a bow that arches upward. The curve itself
     * reaches only {@link #APEX_RISE_FRACTION} of it.
     */
    public double riseSs() {
        return riseSs;
    }

    /** @param t from 0, the start of the curve, to 1, its end; X is not linear in it */
    public double xAtSs(double t) {
        return new CubicAxis(startXSs(), startControlXSs(), endControlXSs(), endXSs()).at(t);
    }

    /** @param t from 0, the start of the curve, to 1, its end */
    public double yAtSs(double t) {
        return new CubicAxis(baseYSs(), controlYSs(), controlYSs(), baseYSs()).at(t);
    }

    /** One coordinate of the four points of a cubic. */
    private record CubicAxis(double start, double startControl, double endControl, double end) {

        /** The Bernstein coefficient of the two interior control points. */
        private static final int INTERIOR_COEFFICIENT = 3;

        double at(double t) {
            var mt = 1.0 - t;

            return mt * mt * mt * start
                + INTERIOR_COEFFICIENT * mt * mt * t * startControl
                + INTERIOR_COEFFICIENT * mt * t * t * endControl
                + t * t * t * end;
        }
    }

    /** The box of the ends and the control points. It is taller than the curve. */
    public Rectangle2D.Double controlHullSs() {
        var hullSs = new Rectangle2D.Double(startXSs(), baseYSs(), 0, 0);
        hullSs.add(startControlXSs(), controlYSs());
        hullSs.add(endControlXSs(), controlYSs());
        hullSs.add(endXSs(), baseYSs());

        return hullSs;
    }

    /** The closed path between this bow with its rise shifted by {@code riseDeltaSs} and by its negative. */
    public Shape lensSs(double riseDeltaSs) {
        var path = new GeneralPath(Path2D.WIND_NON_ZERO);
        path.moveTo(startXSs(), baseYSs());
        withRiseShiftedBy(riseDeltaSs).appendForwardTo(path);
        withRiseShiftedBy(-riseDeltaSs).appendReversedTo(path);
        path.closePath();

        return path;
    }

    private void appendForwardTo(Path2D path) {
        path.curveTo(startControlXSs(), controlYSs(), endControlXSs(), controlYSs(), endXSs(), baseYSs());
    }

    private void appendReversedTo(Path2D path) {
        path.curveTo(endControlXSs(), controlYSs(), startControlXSs(), controlYSs(), startXSs(), baseYSs());
    }

    private double startControlXSs() {
        return startXSs() + indentSs;
    }

    private double endControlXSs() {
        return endXSs() - indentSs;
    }

    private double controlYSs() {
        return baseYSs() + riseSs;
    }
}
