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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The slur law, the curve and the lens of {@link BezierBow}. */
class BezierBowTest extends UnitTest {

    private static final double HEIGHT_LIMIT_SS = 2.0;
    private static final double HEIGHT_RATIO = 0.25;

    private static final BezierBow.SlurShape SHAPE = new BezierBow.SlurShape(HEIGHT_LIMIT_SS, HEIGHT_RATIO);

    /** LilyPond's {@code max_fraction}. */
    private static final double NARROW_INDENT_FRACTION = 1.0 / 3.1;

    /** The indent of a wide bow approaches this many times its height limit. */
    private static final int WIDE_INDENT_HEIGHTS = 2;

    private static final double NARROW_WIDTH_SS = 1.0e-3;
    private static final double WIDE_WIDTH_SS = 1.0e5;

    /** For a value that the law only approaches. */
    private static final double LIMIT_TOLERANCE = 1.0e-3;

    private static final double TOLERANCE_SS = 1.0e-9;

    private static final double START_XSS = 3.0;
    private static final double BASE_YSS = -1.0;

    /** A step along the curve short enough that X is linear in it. */
    private static final double START_STEP = 1.0e-9;

    /** X of the first cubic leaves its start at three times the distance to the first control point. */
    private static final int CUBIC_START_SPEED = 3;

    private static final double MIDDLE = 0.5;

    private static final double RISE_SS = 2.0;
    private static final double RISE_DELTA_SS = 0.4;

    /** Well inside the lens or outside it, at its middle. */
    private static final double PROBE_SS = 0.05;

    private static final double WIDTH_SS = 8.0;

    private static BezierBow bowOfWidth(double widthSs) {
        return BezierBow.shapedBy(new BezierBow.Baseline(START_XSS, START_XSS + widthSs, BASE_YSS), SHAPE);
    }

    private static double indentSs(BezierBow bow) {
        return (bow.xAtSs(START_STEP) - bow.startXSs()) / (CUBIC_START_SPEED * START_STEP);
    }

    /**
     * Corpus for the indent: {@code max_fraction} in {@code get_slur_indent_height} of LilyPond's
     * {@code lily/bezier-bow.cc}, which holds for every bow.
     */
    @Test
    void testANarrowBowRisesAndIndentsByItsPartsOfTheWidth() {
        var bow = bowOfWidth(NARROW_WIDTH_SS);

        assertThat(bow.riseSs() / NARROW_WIDTH_SS).isCloseTo(HEIGHT_RATIO, within(LIMIT_TOLERANCE));
        assertThat(indentSs(bow) / NARROW_WIDTH_SS).isCloseTo(NARROW_INDENT_FRACTION, within(LIMIT_TOLERANCE));
    }

    @Test
    void testAWideBowApproachesItsHeightLimitFromBelow() {
        var bow = bowOfWidth(WIDE_WIDTH_SS);

        assertThat(bow.riseSs())
            .isLessThan(HEIGHT_LIMIT_SS)
            .isCloseTo(HEIGHT_LIMIT_SS, within(LIMIT_TOLERANCE));
        assertThat(indentSs(bow))
            .isCloseTo(WIDE_INDENT_HEIGHTS * HEIGHT_LIMIT_SS, within(LIMIT_TOLERANCE));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-RISE_SS, RISE_SS})
    void testACurveIsItsMirrorImageAndReachesItsApexFractionAtTheMiddle(double riseSs) {
        var bow = bowOfWidth(WIDTH_SS).withRiseSs(riseSs);

        assertThat(bow.yAtSs(0)).isCloseTo(BASE_YSS, within(TOLERANCE_SS));
        assertThat(bow.yAtSs(1)).isCloseTo(BASE_YSS, within(TOLERANCE_SS));
        assertThat(bow.yAtSs(MIDDLE))
            .isCloseTo(BASE_YSS + BezierBow.APEX_RISE_FRACTION * riseSs, within(TOLERANCE_SS));

        for (var t : new double[] {0, START_STEP, MIDDLE / 2, MIDDLE}) {
            assertThat(bow.xAtSs(t) + bow.xAtSs(1 - t))
                .as("X at %s and its mirror", t)
                .isCloseTo(bow.startXSs() + bow.endXSs(), within(TOLERANCE_SS));
            assertThat(bow.yAtSs(t)).as("Y at %s", t).isCloseTo(bow.yAtSs(1 - t), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {-RISE_SS, RISE_SS})
    void testALensHoldsWhatLiesBetweenTheTwoShiftedCurves(double riseSs) {
        var center = bowOfWidth(WIDTH_SS).withRiseSs(riseSs);
        var lens = center.lensSs(RISE_DELTA_SS);
        var middleXSs = center.xAtSs(MIDDLE);
        // Y from the baseline toward the apex of this bow.
        var outward = Math.signum(riseSs);
        var innerApexYSs = center.withRiseShiftedBy(-outward * RISE_DELTA_SS).yAtSs(MIDDLE);
        var outerApexYSs = center.withRiseShiftedBy(outward * RISE_DELTA_SS).yAtSs(MIDDLE);

        assertThat(lens.contains(middleXSs, center.yAtSs(MIDDLE))).as("on the center curve").isTrue();
        assertThat(lens.contains(middleXSs, innerApexYSs + outward * PROBE_SS)).as("just past the inner edge").isTrue();
        assertThat(lens.contains(middleXSs, outerApexYSs - outward * PROBE_SS))
            .as("just short of the outer edge")
            .isTrue();
        assertThat(lens.contains(middleXSs, innerApexYSs - outward * PROBE_SS)).as("inside the inner curve").isFalse();
        assertThat(lens.contains(middleXSs, outerApexYSs + outward * PROBE_SS)).as("past the outer curve").isFalse();
    }
}
