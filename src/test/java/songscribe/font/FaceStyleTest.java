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

import java.util.List;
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

    private record NearestCase(String rule, String style, List<String> candidates, String expected) {

        @Override
        public String toString() {
            return rule + ": '" + style + "' among " + candidates + " → '" + expected + "'";
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nearestCases")
    void testTheNearestStyleKeepsTheSlantThenTheWeightThenTheWidth(NearestCase testCase) {
        var candidates = testCase.candidates().stream().map(FaceStyle::parse).toList();

        assertThat(FaceStyle.parse(testCase.style()).nearestOf(candidates))
            .isEqualTo(FaceStyle.parse(testCase.expected()));
    }

    static Stream<NearestCase> nearestCases() {
        return Stream.of(
            new NearestCase("the same style", "Bold Italic",
                List.of("Regular", "Italic", "Bold", "Bold Italic"), "Bold Italic"),
            new NearestCase("the slant before the weight", "Bold Italic", List.of("Bold", "Italic"), "Italic"),
            new NearestCase("an upright style stays upright", "Bold", List.of("Bold Italic", "Regular"), "Regular"),
            new NearestCase("oblique is a slant", "Italic", List.of("Regular", "Oblique"), "Oblique"),
            new NearestCase("no style of the same slant", "Bold Italic", List.of("Regular", "Bold"), "Bold"),
            new NearestCase("the nearest weight", "Black", List.of("Regular", "Medium", "Bold"), "Bold"),
            new NearestCase("no weight is regular", "", List.of("Light", "Regular", "Medium"), "Regular"),
            new NearestCase("equally near, above medium", "Semibold", List.of("Medium", "Bold"), "Bold"),
            new NearestCase("equally near, medium", "Medium", List.of("Semibold", "Regular"), "Regular"),
            new NearestCase("equally near, below medium", "Regular", List.of("Medium", "Light"), "Light"),
            new NearestCase("semibold in a family of two weights", "Semibold", List.of("Regular", "Bold"), "Bold"),
            new NearestCase("medium in a family of two weights", "Medium", List.of("Bold", "Regular"), "Regular"),
            new NearestCase("the same width", "Bold", List.of("Condensed Bold", "Bold"), "Bold"),
            new NearestCase("the same other width", "Condensed Bold",
                List.of("Bold", "Condensed Bold"), "Condensed Bold"),
            new NearestCase("the weight before the width", "Condensed Bold",
                List.of("Condensed", "Bold"), "Bold"),
            new NearestCase("the first of equal ones", "Regular",
                List.of("Condensed", "Expanded"), "Condensed"));
    }
}
