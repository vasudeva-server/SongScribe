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

/** The arithmetic that a zoom gesture does on a percent. */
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

    private record ScaleCase(ZoomPercent percent, double factor) {}

    private static Stream<ScaleCase> casesOf(List<Double> factors) {
        return PERCENTS.stream().flatMap(percent -> factors.stream().map(factor -> new ScaleCase(percent, factor)));
    }

    private static Stream<ScaleCase> casesAbove1() {
        return casesOf(FACTORS_ABOVE_1);
    }

    private static Stream<ScaleCase> casesBelow1() {
        return casesOf(FACTORS_BELOW_1);
    }

    private static Stream<ScaleCase> casesNear1() {
        return casesOf(List.of(BARELY_BELOW_1, 1.0, BARELY_ABOVE_1));
    }

    private static Stream<ScaleCase> allCases() {
        return Stream.of(casesBelow1(), casesNear1(), casesAbove1()).flatMap(cases -> cases).distinct();
    }

    private static Stream<ZoomPercent> percents() {
        return PERCENTS.stream();
    }

    @ParameterizedTest
    @MethodSource("allCases")
    void testScaledByGivesTheNearestWholePercentWithinTheLimits(ScaleCase testCase) {
        var product = testCase.percent().value() * testCase.factor();
        var productWithinTheLimits = Math.clamp(product, ZoomPercent.MIN.value(), ZoomPercent.MAX.value());

        assertThat((double) testCase.percent().scaledBy(testCase.factor()).value())
            .isCloseTo(productWithinTheLimits, within(HALF_A_PERCENT + FLOATING_POINT_ERROR));
    }

    @ParameterizedTest
    @MethodSource("percents")
    void testScaledByStopsAtTheLimitThatItPasses(ZoomPercent percent) {
        assertThat(percent.scaledBy(PAST_THE_HIGHEST)).isEqualTo(ZoomPercent.MAX);
        assertThat(percent.scaledBy(PAST_THE_LOWEST)).isEqualTo(ZoomPercent.MIN);
    }

    @ParameterizedTest
    @MethodSource("casesNear1")
    void testScaledByAFactorNear1GivesTheSamePercent(ScaleCase testCase) {
        assertThat(testCase.percent().scaledBy(testCase.factor())).isEqualTo(testCase.percent());
    }

    @ParameterizedTest
    @MethodSource("casesAbove1")
    void testAFactorAbove1GivesAtLeastOnePercentMoreUpToTheHighest(ScaleCase testCase) {
        var percent = testCase.percent();
        var scaled = percent.scaledBy(testCase.factor());
        var expected = Math.min(ZoomPercent.MAX.value(), Math.max(scaled.value(), percent.value() + 1));

        assertThat(percent.scaledByAtLeastOnePercent(testCase.factor())).isEqualTo(new ZoomPercent(expected));
    }

    @ParameterizedTest
    @MethodSource("casesBelow1")
    void testAFactorBelow1GivesAtLeastOnePercentLessDownToTheLowest(ScaleCase testCase) {
        var percent = testCase.percent();
        var scaled = percent.scaledBy(testCase.factor());
        var expected = Math.max(ZoomPercent.MIN.value(), Math.min(scaled.value(), percent.value() - 1));

        assertThat(percent.scaledByAtLeastOnePercent(testCase.factor())).isEqualTo(new ZoomPercent(expected));
    }

    @ParameterizedTest
    @MethodSource("percents")
    void testScaledByAtLeastOnePercentWithAFactorOf1GivesTheSamePercent(ZoomPercent percent) {
        assertThat(percent.scaledByAtLeastOnePercent(1)).isEqualTo(percent);
    }
}
