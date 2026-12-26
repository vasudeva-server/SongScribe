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
package songscribe.ui.component;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.ui.component.NumericRange.Blank;
import songscribe.ui.component.NumericRange.Bounds;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins which text a {@link NumericRange} lets a field keep.
 */
class NumericRangeTest extends UnitTest {

    private static final int MIN = 10;
    private static final int MAX = 20;

    private record RangeCase(
        String description,
        String text,
        Blank blank,
        boolean accepted
    ) {}

    private static Stream<RangeCase> rangeCases() {
        return Stream.of(
            new RangeCase("below the minimum", "9", Blank.ACCEPTED, false),
            new RangeCase("the minimum", "10", Blank.REJECTED, true),
            new RangeCase("the maximum", "20", Blank.REJECTED, true),
            new RangeCase("above the maximum", "21", Blank.ACCEPTED, false),
            new RangeCase("not a number", "abc", Blank.ACCEPTED, false),
            new RangeCase("spaces around a number", "  15 ", Blank.REJECTED, true),
            new RangeCase("blank, accepted", "   ", Blank.ACCEPTED, true),
            new RangeCase("blank, rejected", "   ", Blank.REJECTED, false),
            new RangeCase("empty, accepted", "", Blank.ACCEPTED, true),
            new RangeCase("empty, rejected", "", Blank.REJECTED, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rangeCases")
    void testOnlyAnIntegerWithinTheBoundsOrAnAcceptedBlankIsAccepted(RangeCase testCase) {
        var range = new NumericRange(new Bounds(MIN, MAX), testCase.blank());

        assertThat(range.acceptsInput(testCase.text())).isEqualTo(testCase.accepted());
    }
}
