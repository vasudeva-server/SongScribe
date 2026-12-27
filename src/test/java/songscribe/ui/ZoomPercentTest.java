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

package songscribe.ui;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.ui.ViewScale.ZoomPercent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The arithmetic that the zoom gestures do on a percent. */
class ZoomPercentTest extends UnitTest {

    private static final int UNEVEN_PERCENT = 137;

    private static final List<ZoomPercent> PERCENTS = List.of(
        ZoomPercent.MIN,
        new ZoomPercent(ZoomPercent.MIN.value() + 1),
        ZoomPercent.NATURAL,
        new ZoomPercent(UNEVEN_PERCENT),
        new ZoomPercent(ZoomPercent.MAX.value() - 1),
        ZoomPercent.MAX
    );

    private static final double HALF_A_PERCENT = 0.5;
    private static final double FLOATING_POINT_ERROR = 1e-9;
    private static final double ROUNDING_TOLERANCE = HALF_A_PERCENT + FLOATING_POINT_ERROR;

    private static final double SMALL_DISTANCE = 0.01;
    private static final double LARGE_DISTANCE = 10_000;

    private static final List<Double> DECIMAL_PERCENTS = List.of(
        ZoomPercent.MIN.value() - LARGE_DISTANCE,
        ZoomPercent.MIN.value() - SMALL_DISTANCE,
        (double) ZoomPercent.MIN.value(),
        ZoomPercent.MIN.value() + SMALL_DISTANCE,
        (double) UNEVEN_PERCENT,
        UNEVEN_PERCENT + HALF_A_PERCENT - SMALL_DISTANCE,
        UNEVEN_PERCENT + HALF_A_PERCENT,
        UNEVEN_PERCENT + HALF_A_PERCENT + SMALL_DISTANCE,
        ZoomPercent.MAX.value() - SMALL_DISTANCE,
        (double) ZoomPercent.MAX.value(),
        ZoomPercent.MAX.value() + SMALL_DISTANCE,
        ZoomPercent.MAX.value() + LARGE_DISTANCE
    );

    /** In notches. One minus the change that it makes is exactly 1 in floating point. */
    private static final double VANISHING_ROTATION = 1e-17;

    /**
     * Wheel rotations in notches: one that vanishes in floating point, one worth less than half a
     * percent at every percent, one worth less than that only at the low percents, larger turns, and
     * one past the limit from every percent. The last one out also gives a negative product.
     */
    private static final List<Double> ROTATIONS_IN =
        List.of(-VANISHING_ROTATION, -0.002, -0.1, -1.0, -14.6, -2000.0);
    private static final List<Double> ROTATIONS_OUT = List.of(VANISHING_ROTATION, 0.002, 0.1, 1.0, 8.0, 40.0);

    private record WheelCase(ZoomPercent percent, double rotation) {

        private double change() {
            return -percent.value() * rotation * ZoomPercent.WHEEL_ZOOM_FACTOR_PER_NOTCH;
        }

        private boolean isWorthMoreThanHalfAPercent() {
            return Math.abs(change()) > ROUNDING_TOLERANCE;
        }
    }

    private static Stream<WheelCase> wheelCases() {
        return PERCENTS.stream()
            .flatMap(percent -> Stream.concat(ROTATIONS_IN.stream(), ROTATIONS_OUT.stream())
                .map(rotation -> new WheelCase(percent, rotation)));
    }

    private static Stream<WheelCase> wheelCasesWorthMoreThanHalfAPercent() {
        return wheelCases().filter(WheelCase::isWorthMoreThanHalfAPercent);
    }

    private static Stream<WheelCase> wheelCasesWorthHalfAPercentOrLess() {
        return wheelCases().filter(testCase -> !testCase.isWorthMoreThanHalfAPercent());
    }

    private static List<Double> decimalPercents() {
        return DECIMAL_PERCENTS;
    }

    private static Stream<ZoomPercent> percents() {
        return PERCENTS.stream();
    }

    private static void assertNearestWithinTheLimits(ZoomPercent actual, double exactPercent) {
        var exactWithinTheLimits = Math.clamp(exactPercent, ZoomPercent.MIN.value(), ZoomPercent.MAX.value());

        assertThat((double) actual.value()).isCloseTo(exactWithinTheLimits, within(ROUNDING_TOLERANCE));
    }

    @ParameterizedTest
    @MethodSource("decimalPercents")
    void testNearestToGivesTheNearestWholePercentWithinTheLimits(double percent) {
        assertNearestWithinTheLimits(ZoomPercent.nearestTo(percent), percent);
    }

    @ParameterizedTest
    @MethodSource("wheelCasesWorthMoreThanHalfAPercent")
    void testATurnWorthMoreThanHalfAPercentGivesTheNearestWholePercentWithinTheLimits(WheelCase testCase) {
        var percent = testCase.percent();

        assertNearestWithinTheLimits(
            percent.scaledByWheel(testCase.rotation()),
            percent.value() + testCase.change()
        );
    }

    @ParameterizedTest
    @MethodSource("wheelCasesWorthHalfAPercentOrLess")
    void testATurnWorthHalfAPercentOrLessGivesOnePercentFurtherUpToTheLimit(WheelCase testCase) {
        var percent = testCase.percent();
        var zoomsIn = testCase.rotation() < 0;
        var limit = zoomsIn ? ZoomPercent.MAX : ZoomPercent.MIN;
        var onePercentFurther = percent.value() + (zoomsIn ? 1 : -1);
        var expected = percent.equals(limit) ? percent.value() : onePercentFurther;

        assertThat(percent.scaledByWheel(testCase.rotation()).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @MethodSource("percents")
    void testNoRotationGivesTheSamePercent(ZoomPercent percent) {
        assertThat(percent.scaledByWheel(0)).isEqualTo(percent);
    }
}
