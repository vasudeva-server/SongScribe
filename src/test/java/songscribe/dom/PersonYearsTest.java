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

import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The range of years that follows the name of a person, at the years on each side of its two ends.
 */
class PersonYearsTest extends UnitTest {

    private record NameCase(String description, String name, PersonYears expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NameCase> nameCases() {
        return Stream.of(
            new NameCase("Sri Chinmoy", Attribution.SRI_CHINMOY, PersonYears.SRI_CHINMOY),
            new NameCase(
                "Sri Chinmoy with spaces around", "  " + Attribution.SRI_CHINMOY + " ", PersonYears.SRI_CHINMOY),
            new NameCase("a blank name", " \n ", PersonYears.SRI_CHINMOY),
            new NameCase("another person", "Swami Vivekananda", PersonYears.ANYONE_ELSE),
            new NameCase("two names on one line", Attribution.SRI_CHINMOY + " and Tagore", PersonYears.ANYONE_ELSE),
            new NameCase("two names on two lines", Attribution.SRI_CHINMOY + "\nTagore", PersonYears.ANYONE_ELSE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testTheNameDecidesTheYears(NameCase testCase) {
        assertThat(PersonYears.of(testCase.name())).isEqualTo(testCase.expected());
    }

    private record DateCase(PersonYears years, PartialDate date, boolean contained) {}

    /** No date has a year after the last year of {@link PersonYears#ANYONE_ELSE}, so no row gives one. */
    static Stream<DateCase> dateCases() {
        var chinmoy = PersonYears.SRI_CHINMOY;
        var other = PersonYears.ANYONE_ELSE;

        return Stream.of(
            new DateCase(chinmoy, lastDayOf(chinmoy.firstYear() - 1), false),
            new DateCase(chinmoy, yearOnly(chinmoy.firstYear()), true),
            new DateCase(chinmoy, lastMonthOf(chinmoy.lastYear()), true),
            new DateCase(chinmoy, yearOnly(chinmoy.lastYear() + 1), false),
            new DateCase(other, yearOnly(other.firstYear() - 1), false),
            new DateCase(other, yearOnly(other.firstYear()), true),
            new DateCase(other, lastDayOf(other.lastYear()), true)
        );
    }

    private static PartialDate yearOnly(int year) {
        return new PartialDate.YearOnly(Year.of(year));
    }

    private static PartialDate lastMonthOf(int year) {
        return new PartialDate.MonthOfYear(YearMonth.of(year, Month.DECEMBER));
    }

    private static PartialDate lastDayOf(int year) {
        return new PartialDate.YearMonthDay(YearMonth.of(year, Month.DECEMBER).atEndOfMonth());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testADateIsContainedWhenItsYearIsInTheRange(DateCase testCase) {
        assertThat(testCase.years().contains(testCase.date())).isEqualTo(testCase.contained());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource
    void testAnAbsentDateIsInEveryRange(PersonYears years) {
        assertThat(years.contains(PartialDate.EmptyDate.INSTANCE)).isTrue();
    }
}
