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

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class CreditedNameTest extends UnitTest {

    private static final CreditedName NAME_FOR_MUSIC = new CreditedName("Composer");

    private record NameCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NameCase> nameCases() {
        var sriChinmoy = CreditedName.SRI_CHINMOY.text();

        return Stream.of(
            new NameCase("a plain name stays", sriChinmoy, sriChinmoy),
            new NameCase("padding is trimmed and a run of spaces becomes one", "  Sri   Chinmoy  ", sriChinmoy),
            new NameCase("a blank line becomes one line break", "First\n\nSecond", "First\nSecond"),
            new NameCase("a line of spaces becomes one line break", "First\n \nSecond", "First\nSecond"),
            new NameCase("a space before a blank line goes", "First \n\nSecond", "First\nSecond"),
            new NameCase("spaces in front of a second line go", "First\n  Second", "First\nSecond"),
            new NameCase("line breaks around the name are trimmed", "\nFirst\n", "First"),
            new NameCase(
                "quotes, dashes and dots become typographic", "\"Name\" -- it's ...", "“Name” — it’s …"),
            new NameCase("a short A stays", "Brahmă", "Brahmă"),
            new NameCase("empty text credits Sri Chinmoy", "", sriChinmoy),
            new NameCase("text of only whitespace credits Sri Chinmoy", " \n\t ", sriChinmoy),
            new NameCase("text of only invisible characters credits Sri Chinmoy", "\u00A0\u200B", sriChinmoy),
            new NameCase("a line of a no-break space goes", "First\n\u00A0\nSecond", "First\nSecond")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testTheNameIsNormalized(NameCase testCase) {
        assertThat(new CreditedName(testCase.raw()).text()).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testNormalizingANormalizedNameChangesNothing(NameCase testCase) {
        var once = new CreditedName(testCase.raw());

        assertThat(new CreditedName(once.text())).isEqualTo(once);
    }

    private record WordsCase(String description, String text, CreditedName expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WordsCase> wordsCases() {
        return Stream.of(
            new WordsCase("empty text is the name of the music", "", NAME_FOR_MUSIC),
            new WordsCase("text of only whitespace is the name of the music", " \n\t ", NAME_FOR_MUSIC),
            new WordsCase("text of only a no-break space is the name of the music", "\u00A0", NAME_FOR_MUSIC),
            new WordsCase("a named lyricist is kept", "Lyricist", new CreditedName("Lyricist"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wordsCases")
    void testTheNameForTheWordsIsTheLyricistOrElseTheComposer(WordsCase testCase) {
        assertThat(CreditedName.forWords(testCase.text(), NAME_FOR_MUSIC)).isEqualTo(testCase.expected());
    }

    private record YearsCase(String description, String name, PersonYears expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<YearsCase> yearsCases() {
        var sriChinmoy = CreditedName.SRI_CHINMOY.text();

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
        assertThat(new CreditedName(testCase.name()).years()).isEqualTo(testCase.expected());
    }
}
