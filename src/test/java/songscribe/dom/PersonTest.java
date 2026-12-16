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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class PersonTest extends UnitTest {

    private static final Person COMPOSER = new Person("Composer");

    private record NameCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NameCase> nameCases() {
        var sriChinmoy = Person.SRI_CHINMOY.name();

        return Stream.of(
            new NameCase("a plain name stays", sriChinmoy, sriChinmoy),
            new NameCase("padding is trimmed and a run of spaces becomes one", "  Sri   Chinmoy  ", sriChinmoy),
            new NameCase("a blank line becomes one line break", "First\n\nSecond", "First\nSecond"),
            new NameCase("a line of spaces becomes one line break", "First\n \nSecond", "First\nSecond"),
            new NameCase("a space before a blank line goes", "First \n\nSecond", "First\nSecond"),
            new NameCase("line breaks around the name are trimmed", "\nFirst\n", "First"),
            new NameCase(
                "quotes, dashes and dots become typographic", "\"Name\" -- it's ...", "“Name” — it’s …"),
            new NameCase("a short A stays", "Brahmă", "Brahmă"),
            new NameCase("empty text credits Sri Chinmoy", "", sriChinmoy),
            new NameCase("text of only whitespace credits Sri Chinmoy", " \n\t ", sriChinmoy)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testTheNameIsNormalized(NameCase testCase) {
        assertThat(new Person(testCase.raw()).name()).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testAPersonOfTheNameOfAPersonIsThatPerson(NameCase testCase) {
        var once = new Person(testCase.raw());

        assertThat(new Person(once.name())).isEqualTo(once);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", " \n\t "})
    void testABlankLyricistIsTheComposer(String text) {
        assertThat(Person.lyricist(text, COMPOSER)).isEqualTo(COMPOSER);
    }

    private record YearsCase(String description, String name, PersonYears expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<YearsCase> yearsCases() {
        var sriChinmoy = Person.SRI_CHINMOY.name();

        return Stream.of(
            new YearsCase("Sri Chinmoy", sriChinmoy, PersonYears.SRI_CHINMOY),
            new YearsCase("another person", "Swami Vivekananda", PersonYears.ANYONE_ELSE),
            new YearsCase("two names on one line", sriChinmoy + " and Tagore", PersonYears.ANYONE_ELSE),
            new YearsCase("two names on two lines", sriChinmoy + "\nTagore", PersonYears.ANYONE_ELSE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("yearsCases")
    void testTheNameDecidesTheYears(YearsCase testCase) {
        assertThat(new Person(testCase.name()).years()).isEqualTo(testCase.expected());
    }
}
