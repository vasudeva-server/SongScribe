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

    private record NameCase(String name, int firstYear, int lastYear) {

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<NameCase> nameCases() {
        return Stream.of(
            new NameCase(Attribution.SRI_CHINMOY, 1942, 2007),
            new NameCase("Swami Vivekananda", 1000, 9999),
            new NameCase(Attribution.SRI_CHINMOY + " and Tagore", 1000, 9999)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testTheNameDecidesTheFirstAndTheLastYear(NameCase testCase) {
        var years = PersonYears.of(testCase.name());

        assertThat(years.firstYear()).isEqualTo(testCase.firstYear());
        assertThat(years.lastYear()).isEqualTo(testCase.lastYear());
    }

    private record DateCase(PersonYears years, String isoDate, boolean contained) {}

    static Stream<DateCase> dateCases() {
        return Stream.of(
            new DateCase(PersonYears.SRI_CHINMOY, "1941-12-31", false),
            new DateCase(PersonYears.SRI_CHINMOY, "1942", true),
            new DateCase(PersonYears.SRI_CHINMOY, "2007-12", true),
            new DateCase(PersonYears.SRI_CHINMOY, "2008-01", false),
            new DateCase(PersonYears.ANYONE_ELSE, "0999", false),
            new DateCase(PersonYears.ANYONE_ELSE, "1000-01-01", true),
            new DateCase(PersonYears.ANYONE_ELSE, "9999", true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testADateIsContainedWhenItsYearIsInTheRange(DateCase testCase) {
        var date = PartialDate.parseIsoDate(testCase.isoDate());

        assertThat(date).isNotNull();
        assertThat(testCase.years().contains(date)).isEqualTo(testCase.contained());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource
    void testAnAbsentDateIsInEveryRange(PersonYears years) {
        assertThat(years.contains(PartialDate.EmptyDate.INSTANCE)).isTrue();
    }
}
