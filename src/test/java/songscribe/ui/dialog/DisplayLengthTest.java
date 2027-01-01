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

package songscribe.ui.dialog;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.PageMargins;
import songscribe.dom.Ss;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DisplayLengthTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    /** One step of the last of the two decimal places. */
    private static final double LAST_PLACE_STEP = 0.01;

    private static final double ROUNDING = 1e-9;

    /** A double has at most 309 digits before the decimal separator. */
    private static final int DIGITS_TOO_LARGE_FOR_A_DOUBLE = 310;

    private static final List<Double> LENGTHS_INCHES = List.of(0.25, 0.654321, 1.0, 8.2677);

    /** @param inches the length that the text says when inches are the default, or {@code null} when it is refused */
    private record ParseCase(String text, @Nullable Double inches) {

        @Override
        public String toString() {
            return '\'' + text + '\'';
        }
    }

    private static Stream<ParseCase> parseCases() {
        return Stream.of(
            new ParseCase("1", 1.0),
            new ParseCase("1.5", 1.5),
            new ParseCase("1,5", 1.5),
            new ParseCase(".5", 0.5),
            new ParseCase("5.", 5.0),
            new ParseCase("1.5.", null),
            new ParseCase("1,5,", null),
            new ParseCase(".", null),
            new ParseCase(",", null),
            new ParseCase("", null),
            new ParseCase("-1", null),
            new ParseCase("+1", null),
            new ParseCase("1e3", null),
            new ParseCase("NaN", null),
            new ParseCase("Infinity", null),
            new ParseCase("1d", null),
            new ParseCase("9".repeat(DIGITS_TOO_LARGE_FOR_A_DOUBLE), null),
            new ParseCase("1.5in", 1.5),
            new ParseCase("1.5 in", 1.5),
            new ParseCase("1.5\"", 1.5),
            new ParseCase("1.5 \"", 1.5),
            new ParseCase("2.54 cm", 1.0),
            new ParseCase("2,54cm", 1.0),
            new ParseCase("25.4 mm", 1.0),
            new ParseCase(".5 in", 0.5),
            new ParseCase("1.5  in", null),
            new ParseCase("1.5 i", null),
            new ParseCase("1.5 c", null),
            new ParseCase("1.5 pt", null),
            new ParseCase("in", null),
            new ParseCase("in 1.5", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("parseCases")
    void testOnlyADecimalNumberWithAnOptionalUnitIsALength(ParseCase testCase) {
        var length = new DisplayLength(LengthUnit.INCHES).parse(testCase.text());
        var inches = testCase.inches();

        if (inches == null) {
            assertThat(length).isNull();
        } else {
            assertThat(length).isNotNull();
            assertThat(length.value()).isCloseTo(DocumentScale.inchesToSs(inches).value(), within(TOLERANCE_SS));
        }
    }

    @Test
    void testOnlyANumberWithNoUnitTakesTheUnitOfTheDialog() {
        var centimeters = new DisplayLength(LengthUnit.CENTIMETERS);
        var inches = new DisplayLength(LengthUnit.INCHES);

        assertThat(centimeters.parse("2")).isEqualTo(inches.parse("2 cm"));
        assertThat(centimeters.parse("2 in")).isEqualTo(inches.parse("2"));
    }

    /** @param number the length in {@code unit} */
    private record FormatCase(LengthUnit unit, double number, String expected) {}

    private static Stream<FormatCase> formatCases() {
        return Stream.of(
            new FormatCase(LengthUnit.INCHES, 1, "1 in"),
            new FormatCase(LengthUnit.INCHES, 0.5, "0.5 in"),
            new FormatCase(LengthUnit.INCHES, 0.625, "0.63 in"),
            new FormatCase(LengthUnit.CENTIMETERS, 2.54, "2.54 cm"),
            new FormatCase(LengthUnit.CENTIMETERS, 10, "10 cm"));
    }

    @ParameterizedTest
    @MethodSource("formatCases")
    void testTheShownTextIsTheNearestHundredthWithTheUnitAndNoZeroAtTheEnd(FormatCase testCase) {
        var unit = testCase.unit();
        var length = DocumentScale.inchesToSs(unit.toInches(testCase.number()));

        assertThat(new DisplayLength(unit).format(length)).isEqualTo(testCase.expected());
    }

    @ParameterizedTest
    @EnumSource(LengthUnit.class)
    void testTheShownTextIsReadWithinHalfOfTheLastPlace(LengthUnit unit) {
        var display = new DisplayLength(unit);

        for (var inches : LENGTHS_INCHES) {
            var length = DocumentScale.inchesToSs(inches);

            var read = display.parse(display.format(length));

            assertThat(read).isNotNull();
            assertThat(display.inUnit(read)).isCloseTo(display.inUnit(length), within(LAST_PLACE_STEP / 2 + ROUNDING));
        }
    }

    private record LimitCase(LengthUnit unit, Ss least) {}

    private static Stream<LimitCase> limitCases() {
        return Arrays.stream(LengthUnit.values()).flatMap(unit -> Stream.of(
            new LimitCase(unit, PageMargins.PRINTABLE_MARGIN),
            new LimitCase(unit, PageMargins.LEAST_BOTTOM_MARGIN),
            new LimitCase(unit, MarginLimits.LEAST_LINE_WIDTH),
            new LimitCase(unit, MarginLimits.LEAST_CONTENT_HEIGHT)));
    }

    @ParameterizedTest
    @MethodSource("limitCases")
    void testTheShownLimitIsTheSmallestNumberThatIsAccepted(LimitCase testCase) {
        var display = new DisplayLength(testCase.unit());

        var limit = display.limitInUnit(testCase.least());

        var atLimit = display.parse(textOf(limit));
        var below = display.parse(textOf(limit - LAST_PLACE_STEP));
        assertThat(atLimit).isNotNull();
        assertThat(atLimit.isAtLeast(testCase.least())).isTrue();
        assertThat(below).isNotNull();
        assertThat(below.isAtLeast(testCase.least())).isFalse();
    }

    private static String textOf(double number) {
        return String.format(Locale.ROOT, "%.2f", number);
    }
}
