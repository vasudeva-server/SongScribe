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

package songscribe.dom;

import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class PartialDateTest extends UnitTest {

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"1983", "  1983", "1983 ", "\t1983\n"})
    void testParseYearIgnoresTheWhitespaceAroundAYear(String text) {
        assertThat(PartialDate.parseYear(text)).isEqualTo(Year.parse("1983"));
    }

    static final String LOCALE_WITH_OWN_DIGITS = "ar-EG-u-nu-arab";
    private final Locale originalLocale = Locale.getDefault();
    private static final int YEAR = 1975;
    private static final int DAY_OF_MONTH = 4;
    private static final int LAST_DAY_OF_APRIL = 30;
    private static final int LEAP_DAY = 29;
    private static final int LEAP_YEAR = 2024;
    private static final int NON_LEAP_YEAR = 2023;

    private record DisplayCase(String description, PartialDate.Stated date, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DisplayCase> displayCases() {
        var day = LocalDate.of(YEAR, Month.MAY, DAY_OF_MONTH);

        return Stream.of(
            new DisplayCase("a year", new PartialDate.YearOnly(Year.of(YEAR)), "1975"),
            new DisplayCase("a month", new PartialDate.MonthOfYear(YearMonth.from(day)), "May 1975"),
            new DisplayCase("a day", new PartialDate.YearMonthDay(day), "May 4, 1975")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("displayCases")
    void testDisplayTextIsAsTheScoreShowsIt(DisplayCase testCase) {
        assertThat(testCase.date().displayText(MonthStyle.FULL)).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("displayCases")
    void testDisplayTextUsesTheDigits0To9InALocaleWithItsOwnDigits(DisplayCase testCase) {
        Locale.setDefault(Locale.forLanguageTag(LOCALE_WITH_OWN_DIGITS));

        assertThat(testCase.date().displayText(MonthStyle.FULL)).isEqualTo(testCase.expected());
    }

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(originalLocale);
    }

    private record DayInMonthCase(YearMonth yearMonth, int day, boolean kept) {

        @Override
        public String toString() {
            return yearMonth + "-" + day + (kept ? " is kept" : " is dropped");
        }
    }

    static Stream<DayInMonthCase> dayInMonthCases() {
        var april = YearMonth.of(YEAR, Month.APRIL);
        var februaryOfLeapYear = YearMonth.of(LEAP_YEAR, Month.FEBRUARY);
        var februaryOfOtherYear = YearMonth.of(NON_LEAP_YEAR, Month.FEBRUARY);

        return Stream.of(
            new DayInMonthCase(april, LAST_DAY_OF_APRIL, true),
            new DayInMonthCase(april, LAST_DAY_OF_APRIL + 1, false),
            new DayInMonthCase(februaryOfLeapYear, LEAP_DAY, true),
            new DayInMonthCase(februaryOfOtherYear, LEAP_DAY, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dayInMonthCases")
    void testOfDayInMonthKeepsADayThatTheMonthHasAndDropsOneThatItDoesNot(DayInMonthCase testCase) {
        var expected = testCase.kept()
            ? new PartialDate.YearMonthDay(testCase.yearMonth().atDay(testCase.day()))
            : new PartialDate.MonthOfYear(testCase.yearMonth());

        assertThat(PartialDate.ofDayInMonth(testCase.yearMonth(), testCase.day())).isEqualTo(expected);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "  ", "198", "19830", "-983", "19 83", "1970s", "1983-02", "Spring"})
    void testParseYearGivesNullForTextThatIsNotAYear(String text) {
        assertThat(PartialDate.parseYear(text)).isNull();
    }
}
