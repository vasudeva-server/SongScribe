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

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Rectangle;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

class UsableAreaTest extends UnitTest {

    // Away from the origin, so that a bound measured from zero shows up.
    private static final UsableArea AREA = new UsableArea(new Rectangle(100, 200, 800, 600));

    private record ClampCase(String description, Rectangle bounds, Rectangle expected) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ClampCase> clampCases() {
        return Stream.of(
            new ClampCase("inside stays", new Rectangle(150, 250, 300, 200), new Rectangle(150, 250, 300, 200)),
            new ClampCase("past the left and top", new Rectangle(0, 10, 300, 200), new Rectangle(100, 200, 300, 200)),
            new ClampCase("past the right and bottom",
                new Rectangle(700, 700, 300, 200), new Rectangle(600, 600, 300, 200)),
            new ClampCase("wider than the area", new Rectangle(300, 250, 900, 200), new Rectangle(100, 250, 800, 200)),
            new ClampCase("taller than the area", new Rectangle(150, 500, 300, 700), new Rectangle(150, 200, 300, 600))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clampCases")
    void testClampMovesAndShrinksOnlyAsFarAsNeeded(ClampCase testCase) {
        assertThat(AREA.clamp(testCase.bounds())).isEqualTo(testCase.expected());
    }
}
