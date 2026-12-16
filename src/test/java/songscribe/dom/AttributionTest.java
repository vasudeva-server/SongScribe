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

import java.time.Year;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class AttributionTest extends UnitTest {

    private record RawTextCase(String description, String raw) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RawTextCase> rawTextCases() {
        return Stream.of(
            new RawTextCase("padding and a run of spaces", "  New   York  "),
            new RawTextCase("straight quotes, a double hyphen and dots", "\"Place\" -- it's ..."),
            new RawTextCase("a short A", "Brahmă"),
            new RawTextCase("empty text", ""),
            new RawTextCase("text of only whitespace", " \n\t ")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rawTextCases")
    void testNormalizePlaceIsIdempotent(RawTextCase testCase) {
        var once = Attribution.normalizePlace(testCase.raw());

        assertThat(Attribution.normalizePlace(once)).isEqualTo(once);
    }

    @Test
    void testAWordsDateThatEqualsTheMusicDateIsAbsent() {
        var person = Person.SRI_CHINMOY;
        var date = new PartialDate.YearOnly(Year.of(PersonYears.SRI_CHINMOY.firstYear()));

        var attribution = new Attribution(
            "", new MusicCredit(person, date, false), new WordsCredit(person, LyricsSource.LYRICIST, date), false);

        assertThat(attribution.words().date()).isEqualTo(PartialDate.EmptyDate.INSTANCE);
    }
}
