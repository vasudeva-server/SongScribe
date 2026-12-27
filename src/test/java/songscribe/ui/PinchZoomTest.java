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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.ui.ViewScale.ZoomPercent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PinchZoomTest extends UnitTest {

    /** Each is worth less than half a percent of zoom at every start, so one step alone changes nothing. */
    private static final double SLOW_STEP_IN = 0.0009;
    private static final double SLOW_STEP_OUT = -0.0009;

    private static final double FAST_STEP_IN = 0.1;
    private static final double FAST_STEP_OUT = -0.1;

    /** Passes a limit from every percent. */
    private static final double PAST_THE_HIGHEST = 100;
    private static final double PAST_THE_LOWEST = -0.99;

    private static final int STEP_COUNT = 300;

    private static final double HALF_A_PERCENT = 0.5;
    private static final double FLOATING_POINT_ERROR = 1e-9;

    private static final List<ZoomPercent> STARTS =
        List.of(ZoomPercent.MIN, ZoomPercent.NATURAL, new ZoomPercent(137), new ZoomPercent(400));

    private record PinchCase(ZoomPercent start, double magnification) {}

    private static Stream<PinchCase> pinchCases() {
        return STARTS.stream().flatMap(start ->
            Stream.of(SLOW_STEP_IN, SLOW_STEP_OUT, FAST_STEP_IN, FAST_STEP_OUT)
                .map(magnification -> new PinchCase(start, magnification)));
    }

    private static ZoomPercent pinch(PinchZoom pinchZoom, ZoomPercent start, double magnification, int stepCount) {
        var percent = start;

        for (var i = 0; i < stepCount; i++) {
            percent = pinchZoom.step(percent, magnification);
        }

        return percent;
    }

    @ParameterizedTest
    @MethodSource("pinchCases")
    void testManyStepsGiveTheZoomOfOneStepOfTheSameMovement(PinchCase testCase) {
        var start = testCase.start();
        var movement = Math.pow(1 + testCase.magnification(), STEP_COUNT) - 1;

        assertThat(pinch(new PinchZoom(), start, testCase.magnification(), STEP_COUNT))
            .isEqualTo(new PinchZoom().step(start, movement));
    }

    @ParameterizedTest
    @MethodSource("pinchCases")
    void testOneStepGivesTheNearestPercent(PinchCase testCase) {
        var start = testCase.start();
        var magnification = testCase.magnification();
        var product = start.value() * (1 + magnification);
        var productWithinTheLimits = Math.clamp(product, ZoomPercent.MIN.value(), ZoomPercent.MAX.value());

        assertThat((double) new PinchZoom().step(start, magnification).value())
            .isCloseTo(productWithinTheLimits, within(HALF_A_PERCENT + FLOATING_POINT_ERROR));
    }

    @Test
    void testASlowPinchChangesTheZoom() {
        assertThat(pinch(new PinchZoom(), ZoomPercent.NATURAL, SLOW_STEP_IN, STEP_COUNT))
            .isGreaterThan(ZoomPercent.NATURAL);
        assertThat(pinch(new PinchZoom(), ZoomPercent.NATURAL, SLOW_STEP_OUT, STEP_COUNT))
            .isLessThan(ZoomPercent.NATURAL);
    }

    @ParameterizedTest
    @MethodSource("pinchCases")
    void testAPinchStartsAgainFromAZoomThatChangedElsewhere(PinchCase testCase) {
        var pinchZoom = new PinchZoom();
        pinch(pinchZoom, ZoomPercent.MAX, FAST_STEP_OUT, 1);

        assertThat(pinch(pinchZoom, testCase.start(), testCase.magnification(), STEP_COUNT))
            .isEqualTo(pinch(new PinchZoom(), testCase.start(), testCase.magnification(), STEP_COUNT));
    }

    @Test
    void testAStepAfterALimitStartsFromTheLimit() {
        var pinchZoom = new PinchZoom();

        assertThat(pinchZoom.step(ZoomPercent.NATURAL, PAST_THE_HIGHEST)).isEqualTo(ZoomPercent.MAX);
        assertThat(pinchZoom.step(ZoomPercent.MAX, FAST_STEP_OUT))
            .isEqualTo(new PinchZoom().step(ZoomPercent.MAX, FAST_STEP_OUT));

        assertThat(pinchZoom.step(ZoomPercent.NATURAL, PAST_THE_LOWEST)).isEqualTo(ZoomPercent.MIN);
        assertThat(pinchZoom.step(ZoomPercent.MIN, FAST_STEP_IN))
            .isEqualTo(new PinchZoom().step(ZoomPercent.MIN, FAST_STEP_IN));
    }
}
