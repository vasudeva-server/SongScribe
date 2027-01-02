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

import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class FontSizeRangeTest extends UnitTest {

    private static final int LEAST_BETWEEN_STEPS = 13;

    private static final int GREATEST_BETWEEN_STEPS = 35;

    /**
     * Each different range of a role, and one whose greatest size is at no step. The range of the title
     * reaches all three rules.
     */
    private static Stream<FontSizeRange> ranges() {
        var betweenSteps =
            new FontSizeRange(new FontSize(LEAST_BETWEEN_STEPS), new FontSize(GREATEST_BETWEEN_STEPS));

        return Stream.concat(Stream.of(FontKey.values()).map(FontKey::sizes).distinct(), Stream.of(betweenSteps));
    }

    @ParameterizedTest
    @MethodSource("ranges")
    void testTheOfferedSizesAscendFromTheLeastToTheGreatest(FontSizeRange range) {
        var points = range.offeredSizes().stream().map(FontSize::points).toList();

        assertThat(points).isSorted().doesNotHaveDuplicates();
        assertThat(points.getFirst()).isEqualTo(range.least().points());
        assertThat(points.getLast()).isEqualTo(range.greatest().points());
    }

    @ParameterizedTest
    @MethodSource("ranges")
    void testTheOfferedSizesAreTheTwoEndsAndTheStepsBetweenThem(FontSizeRange range) {
        var least = range.least().points();
        var greatest = range.greatest().points();
        var expected = IntStream.rangeClosed(least, greatest)
            .filter(points -> points == least || points == greatest || isAtAStep(points))
            .mapToObj(FontSize::new)
            .toList();

        assertThat(range.offeredSizes()).isEqualTo(expected);
    }

    private static boolean isAtAStep(int points) {
        if (points <= FontSizeRange.LAST_SMALL_SIZE) {
            return true;
        }

        var step = points <= FontSizeRange.LAST_MEDIUM_SIZE ? FontSizeRange.MEDIUM_STEP : FontSizeRange.LARGE_STEP;

        return points % step == 0;
    }
}
