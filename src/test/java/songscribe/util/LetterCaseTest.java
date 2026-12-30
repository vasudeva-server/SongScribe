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

package songscribe.util;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class LetterCaseTest extends UnitTest {

    private record CapitalizedCase(String description, String given, String returned) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<CapitalizedCase> capitalizedStartCases() {
        return Stream.of(
            new CapitalizedCase("lowercase start", "very slow", "Very slow"),
            new CapitalizedCase("capitals kept", "Very Slow", "Very Slow"),
            new CapitalizedCase("start with no case", "(slowly)", "(slowly)"),
            new CapitalizedCase("empty", "", ""),
            // Deseret small long I to its capital, each a surrogate pair
            new CapitalizedCase("supplementary code point", "\uD801\uDC28", "\uD801\uDC00"),
            // The digraph dz with caron has a title case form, U+01C5, distinct from its uppercase U+01C4
            new CapitalizedCase("title case differs from uppercase", "\u01C6", "\u01C5"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("capitalizedStartCases")
    void testCapitalizedStartChangesOnlyTheFirstCharacter(CapitalizedCase testCase) {
        assertThat(LetterCase.CAPITALIZED_START.apply(testCase.given()))
            .isEqualTo(testCase.returned());
    }
}
