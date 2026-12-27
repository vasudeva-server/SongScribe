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

package songscribe.font;

import java.awt.geom.Rectangle2D;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/** The room that ink takes past the nominal ascent and descent of its font. */
class InkBoundsTest extends UnitTest {

    private static final double INK_WIDTH = 5;

    private record OvershootCase(
        String description,
        BiFunction<InkBounds, Integer, Integer> method,
        InkBounds ink,
        int limit,
        int expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("overshootCases")
    void testInkPastTheLimitIsRoundedUpAndInkWithinItIsZero(OvershootCase testCase) {
        assertThat(testCase.method().apply(testCase.ink(), testCase.limit()))
            .isEqualTo(testCase.expected());
    }

    private static InkBounds inkAbove(double height) {
        return new InkBounds(new Rectangle2D.Double(0, -height, INK_WIDTH, height));
    }

    private static InkBounds inkBelow(double depth) {
        return new InkBounds(new Rectangle2D.Double(0, 0, INK_WIDTH, depth));
    }

    static Stream<OvershootCase> overshootCases() {
        var ascent = 10;
        var descent = 8;

        return Stream.of(
            new OvershootCase(
                "stops well short of the ascent", InkBounds::extraAbove, inkAbove(6), ascent, 0
            ),
            new OvershootCase(
                "reaches exactly to the ascent", InkBounds::extraAbove, inkAbove(ascent), ascent, 0
            ),
            new OvershootCase(
                "reaches a fraction past the ascent", InkBounds::extraAbove, inkAbove(13.2), ascent, 4
            ),
            new OvershootCase(
                "stops well short of the descent", InkBounds::extraBelow, inkBelow(3), descent, 0
            ),
            new OvershootCase(
                "reaches exactly to the descent", InkBounds::extraBelow, inkBelow(descent), descent, 0
            ),
            new OvershootCase(
                "reaches a fraction past the descent", InkBounds::extraBelow, inkBelow(11.4), descent, 4
            )
        );
    }
}
