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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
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

    private static final int YEAR = 1975;
    private static final int DAY_OF_MONTH = 4;
    private static final int DAY_PAST_THE_END_OF_APRIL = 31;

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

    @Test
    void testOfDayInMonthKeepsADayThatTheMonthHas() {
        var yearMonth = YearMonth.of(YEAR, Month.APRIL);

        assertThat(PartialDate.ofDayInMonth(yearMonth, DAY_OF_MONTH))
            .isEqualTo(new PartialDate.YearMonthDay(LocalDate.of(YEAR, Month.APRIL, DAY_OF_MONTH)));
    }

    @Test
    void testOfDayInMonthDropsADayThatTheMonthDoesNotHave() {
        var yearMonth = YearMonth.of(YEAR, Month.APRIL);

        assertThat(PartialDate.ofDayInMonth(yearMonth, DAY_PAST_THE_END_OF_APRIL))
            .isEqualTo(new PartialDate.MonthOfYear(yearMonth));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "  ", "198", "19830", "-983", "19 83", "1970s", "1983-02", "Spring"})
    void testParseYearGivesNullForTextThatIsNotAYear(String text) {
        assertThat(PartialDate.parseYear(text)).isNull();
    }
}
