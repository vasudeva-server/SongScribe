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

package songscribe.font;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class FaceStyleTest extends UnitTest {

    private record ItalicOfCase(String upright, String candidate, boolean expected) {

        @Override
        public String toString() {
            return "'" + candidate + "' is " + (expected ? "" : "not ") + "the italic of '" + upright + "'";
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("italicOfCases")
    void testAnItalicIsTheSlantedStyleOfTheSameWeightAndWidth(ItalicOfCase testCase) {
        var upright = FaceStyle.parse(testCase.upright());
        var candidate = FaceStyle.parse(testCase.candidate());

        assertThat(candidate.isItalicOf(upright)).isEqualTo(testCase.expected());
    }

    static Stream<ItalicOfCase> italicOfCases() {
        return Stream.of(
            new ItalicOfCase("Regular", "Italic", true),
            new ItalicOfCase("Roman", "Oblique", true),
            new ItalicOfCase("Bold MT", "Bold Italic MT", true),
            new ItalicOfCase("Semibold", "Semibold Italic", true),
            new ItalicOfCase("", "Italic", true),
            new ItalicOfCase("Bold", "Italic", false),
            new ItalicOfCase("Light", "Italic", false),
            new ItalicOfCase("Italic", "Italic", false),
            new ItalicOfCase("Regular", "Bold", false)
        );
    }
}
