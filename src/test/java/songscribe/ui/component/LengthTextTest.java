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
package songscribe.ui.component;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class LengthTextTest extends UnitTest {

    private record PartialCase(String description, String text, boolean partial) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PartialCase> partialCases() {
        return Stream.of(
            new PartialCase("digits with a period are a length", "12.5", true),
            new PartialCase("digits with a comma are a length", "12,5", true),
            new PartialCase("a number with a unit is a length", "12.5 mm", true),
            new PartialCase("a part of a unit can become a length", "12.5 c", true),
            new PartialCase("a unit with no number can become a length", " in", true),
            new PartialCase("a second separator is no length", "1.2.3", false),
            new PartialCase("a letter of no unit is no length", "12a", false),
            new PartialCase("a sign is no length", "-5", false),
            new PartialCase("a space between digits is no length", "1 2", false),
            new PartialCase("a second space is no length", "1  in", false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("partialCases")
    void testIsPartialAcceptsWhatCanBecomeALength(PartialCase testCase) {
        assertThat(LengthText.isPartial(testCase.text())).isEqualTo(testCase.partial());
    }
}
