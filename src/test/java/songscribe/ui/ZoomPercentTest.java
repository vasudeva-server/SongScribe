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

    private static final List<ZoomPercent> PERCENTS = List.of(
        ZoomPercent.MIN,
        new ZoomPercent(ZoomPercent.MIN.value() + 1),
        ZoomPercent.NATURAL,
        new ZoomPercent(137),
        new ZoomPercent(ZoomPercent.MAX.value() - 1),
        ZoomPercent.MAX
    );

    /** Too near 1 to change any percent by half a percent. */
    private static final double BARELY_ABOVE_1 = 1.0001;
    private static final double BARELY_BELOW_1 = 0.9999;

    /** Each passes a limit from every percent. */
    private static final double PAST_THE_HIGHEST = 100;
    private static final double PAST_THE_LOWEST = 0.01;

    private static final List<Double> FACTORS_ABOVE_1 = List.of(BARELY_ABOVE_1, 1.005, 1.05, 1.73, PAST_THE_HIGHEST);
    private static final List<Double> FACTORS_BELOW_1 =
        List.of(BARELY_BELOW_1, 0.995, 0.95, 0.6, PAST_THE_LOWEST, 0.0, -1.0);

    private static final double HALF_A_PERCENT = 0.5;
    private static final double FLOATING_POINT_ERROR = 1e-9;

    /**
     * Wheel rotations in notches: a precise wheel's fraction too small to change any percent by half
     * a percent, whole and uneven turns, and one past the limit from every percent.
     */
    private static final List<Double> ROTATIONS_IN = List.of(-0.002, -0.1, -1.0, -14.6, -2000.0);
    private static final List<Double> ROTATIONS_OUT = List.of(0.002, 0.1, 1.0, 8.0, 19.8, 40.0);

    private record ScaleCase(ZoomPercent percent, double factor) {}

    private record WheelCase(ZoomPercent percent, double rotation) {}

    private static Stream<WheelCase> wheelCasesOf(List<Double> rotations) {
        return PERCENTS.stream()
            .flatMap(percent -> rotations.stream().map(rotation -> new WheelCase(percent, rotation)));
    }

    private static Stream<WheelCase> wheelCasesIn() {
        return wheelCasesOf(ROTATIONS_IN);
    }

    private static Stream<WheelCase> wheelCasesOut() {
        return wheelCasesOf(ROTATIONS_OUT);
    }

    private static ZoomPercent nearestToTheStep(WheelCase testCase) {
        var factor = 1 - testCase.rotation() * ZoomPercent.WHEEL_ZOOM_FACTOR_PER_NOTCH;

        return ZoomPercent.nearestTo(testCase.percent().value() * factor);
    }

    private static Stream<ScaleCase> casesOf(List<Double> factors) {
        return PERCENTS.stream().flatMap(percent -> factors.stream().map(factor -> new ScaleCase(percent, factor)));
    }

    private static Stream<ScaleCase> casesAbove1() {
        return casesOf(FACTORS_ABOVE_1);
    }

    private static Stream<ScaleCase> casesBelow1() {
        return casesOf(FACTORS_BELOW_1);
    }

    private static Stream<ScaleCase> allCases() {
        return Stream.of(casesBelow1(), casesOf(List.of(1.0)), casesAbove1()).flatMap(cases -> cases);
    }

    private static Stream<ZoomPercent> percents() {
        return PERCENTS.stream();
    }

    private static ZoomPercent nearestToTheProduct(ScaleCase testCase) {
        return ZoomPercent.nearestTo(testCase.percent().value() * testCase.factor());
    }

    @ParameterizedTest
    @MethodSource("allCases")
    void testNearestToGivesTheNearestWholePercentWithinTheLimits(ScaleCase testCase) {
        var product = testCase.percent().value() * testCase.factor();
        var productWithinTheLimits = Math.clamp(product, ZoomPercent.MIN.value(), ZoomPercent.MAX.value());

        assertThat((double) ZoomPercent.nearestTo(product).value())
            .isCloseTo(productWithinTheLimits, within(HALF_A_PERCENT + FLOATING_POINT_ERROR));
    }

    @ParameterizedTest
    @MethodSource("wheelCasesIn")
    void testARotationInGivesAtLeastOnePercentMoreUpToTheHighest(WheelCase testCase) {
        var percent = testCase.percent();
        var expected =
            Math.min(ZoomPercent.MAX.value(), Math.max(nearestToTheStep(testCase).value(), percent.value() + 1));

        assertThat(percent.scaledByWheel(testCase.rotation())).isEqualTo(new ZoomPercent(expected));
    }

    @ParameterizedTest
    @MethodSource("wheelCasesOut")
    void testARotationOutGivesAtLeastOnePercentLessDownToTheLowest(WheelCase testCase) {
        var percent = testCase.percent();
        var expected =
            Math.max(ZoomPercent.MIN.value(), Math.min(nearestToTheStep(testCase).value(), percent.value() - 1));

        assertThat(percent.scaledByWheel(testCase.rotation())).isEqualTo(new ZoomPercent(expected));
    }

    @ParameterizedTest
    @MethodSource("percents")
    void testNoRotationGivesTheSamePercent(ZoomPercent percent) {
        assertThat(percent.scaledByWheel(0)).isEqualTo(percent);
    }
}
