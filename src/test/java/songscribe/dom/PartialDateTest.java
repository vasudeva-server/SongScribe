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
import java.time.Year;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class PartialDateTest extends UnitTest {

    private record IsoCase(String iso, PartialDate date) {}

    static Stream<IsoCase> isoCases() {
        return Stream.of(
            new IsoCase("1983", new PartialDate.YearOnly(Year.parse("1983"))),
            new IsoCase("0983", new PartialDate.YearOnly(Year.parse("0983"))),
            new IsoCase("1983-02", new PartialDate.YearMonth(java.time.YearMonth.parse("1983-02"))),
            new IsoCase("1983-02-28", new PartialDate.YearMonthDay(LocalDate.parse("1983-02-28"))),
            new IsoCase("1984-02-29", new PartialDate.YearMonthDay(LocalDate.parse("1984-02-29")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("isoCases")
    void testParseIsoDateIsTheInverseOfIsoDate(IsoCase testCase) {
        assertThat(testCase.date().isoDate()).isEqualTo(testCase.iso());
        assertThat(PartialDate.parseIsoDate(testCase.iso())).isEqualTo(testCase.date());
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {
        "", "198", "19830", "1983-2", "1983-00", "1983-13", "1983-02-00", "1983-02-29", "1983-02-31", "Spring, 1971"
    })
    void testParseIsoDateRefusesTextThatNamesNoDate(String text) {
        assertThat(PartialDate.parseIsoDate(text)).isNull();
    }
}
