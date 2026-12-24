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
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class AttributionTest extends UnitTest {

    private static final int WORDS_YEAR = 1975;
    private static final int MUSIC_YEAR = 1976;
    private static final int DAY_OF_MONTH = 4;

    private static final CreditedName ALICE = new CreditedName("Alice");
    private static final CreditedName BOB = new CreditedName("Bob");
    private static final CreditedName TRADITIONAL = new CreditedName("Traditional");
    private static final PartialDate WORDS_DATE = new PartialDate.YearOnly(Year.of(WORDS_YEAR));
    private static final PartialDate MUSIC_DATE = new PartialDate.YearOnly(Year.of(MUSIC_YEAR));

    private record RawTextCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record CreditCase(
        String description,
        Attribution attribution,
        boolean hasTranslation,
        List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record DetailCase(String description, Attribution attribution, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RawTextCase> rawTextCases() {
        return Stream.of(
            new RawTextCase("padding and a run of spaces", "  New   York  ", "New York"),
            new RawTextCase(
                "straight quotes, a double hyphen and dots",
                "\"Place\" -- it's ...",
                "“Place” — it’s …"
            ),
            new RawTextCase("a short A", "Brahmă", "Brahmă"),
            new RawTextCase("empty text", "", ""),
            new RawTextCase("text of only whitespace", " \n\t ", ""),
            new RawTextCase("text of only invisible characters", "\u00A0\u200B", "")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rawTextCases")
    void testNormalizePlaceCleansTheTextAndIsIdempotent(RawTextCase testCase) {
        var once = Attribution.PLACE_RULE.clean(testCase.raw());

        assertThat(once).isEqualTo(testCase.expected());
        assertThat(Attribution.PLACE_RULE.clean(once)).isEqualTo(once);
    }

    @Test
    void testAWordsDateThatEqualsTheMusicDateIsAbsent() {
        var name = CreditedName.SRI_CHINMOY;
        var date = new PartialDate.YearOnly(Year.of(PersonYears.SRI_CHINMOY.firstYear()));

        var attribution = new Attribution(
            "",
            new MusicCredit(new Credit<>(name, MusicSource.PERSON, date), false),
            new Credit<>(name,LyricsSource.LYRICIST, date),
            false);

        assertThat(attribution.words().date()).isEqualTo(PartialDate.EmptyDate.INSTANCE);
    }

    private static Attribution credited(
        CreditedName lyricist,
        LyricsSource source,
        CreditedName composer,
        boolean arrangement,
        boolean unofficialTranslation
    ) {
        return new Attribution(
            "",
            new MusicCredit(
                new Credit<>(composer, MusicSource.PERSON, PartialDate.EmptyDate.INSTANCE), arrangement),
            new Credit<>(lyricist, source, PartialDate.EmptyDate.INSTANCE),
            unofficialTranslation);
    }

    private static Attribution credited(CreditedName lyricist, LyricsSource source, CreditedName composer) {
        return credited(lyricist, source, composer, false, false);
    }

    /** The music is from another source than a composer. */
    private static Attribution withOtherMusic(CreditedName lyricist, LyricsSource source, CreditedName origin) {
        var noDate = PartialDate.EmptyDate.INSTANCE;

        return new Attribution(
            "",
            new MusicCredit(new Credit<>(origin, MusicSource.OTHER, noDate), false),
            new Credit<>(lyricist, source, noDate),
            false);
    }

    private static Attribution dated(PartialDate wordsDate, PartialDate musicDate, String place) {
        return new Attribution(
            place,
            new MusicCredit(new Credit<>(ALICE, MusicSource.PERSON, musicDate), false),
            new Credit<>(ALICE, LyricsSource.LYRICIST, wordsDate),
            false);
    }

    private static Attribution undated(String place) {
        return dated(PartialDate.EmptyDate.INSTANCE, PartialDate.EmptyDate.INSTANCE, place);
    }

    static Stream<CreditCase> wordingCases() {
        var sri = CreditedName.SRI_CHINMOY;

        return Stream.of(
            new CreditCase("two people each have a credit, words first",
                credited(ALICE, LyricsSource.LYRICIST, BOB), false, List.of("Words by Alice", "Music by Bob")),
            new CreditCase("a source of text",
                credited(ALICE, LyricsSource.TEXT, BOB), false, List.of("Words from Alice", "Music by Bob")),
            new CreditCase("another source",
                credited(ALICE, LyricsSource.OTHER, BOB), false, List.of("Words: Alice", "Music by Bob")),
            new CreditCase("one person under a source of text does not share a credit",
                credited(ALICE, LyricsSource.TEXT, ALICE), false,
                List.of("Words from Alice", "Music by Alice")),
            new CreditCase("another source of the music",
                withOtherMusic(ALICE, LyricsSource.LYRICIST, TRADITIONAL), false,
                List.of("Words by Alice", "Music: Traditional")),
            new CreditCase("music by Sri Chinmoy is by, whatever the source",
                withOtherMusic(ALICE, LyricsSource.LYRICIST, sri), false,
                List.of("Words by Alice", "Music by Sri Chinmoy")),
            new CreditCase("words by Sri Chinmoy are by, whatever the source",
                credited(sri, LyricsSource.TEXT, BOB), false, List.of("Words by Sri Chinmoy", "Music by Bob")),
            new CreditCase("words and music by Sri Chinmoy under any source are by",
                credited(sri, LyricsSource.OTHER, sri), false,
                List.of("Words and Music by", "Sri Chinmoy"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wordingCases")
    void testTheWordingOfACreditFollowsItsSourceAndSriChinmoyIsAlwaysBy(CreditCase testCase) {
        var lines = testCase.attribution().lines(testCase.hasTranslation());

        assertThat(lines.credits()).isEqualTo(testCase.expected());
    }

    static Stream<CreditCase> sharedCreditCases() {
        var sri = CreditedName.SRI_CHINMOY;
        var twoLines = new CreditedName("Alice\nCarol");

        return Stream.of(
            new CreditCase("one person for words and music shares a credit",
                credited(ALICE, LyricsSource.LYRICIST, ALICE), false,
                List.of("Words and Music by", "Alice")),
            new CreditCase("one name from another source for words and music shares a credit",
                withOtherMusic(TRADITIONAL, LyricsSource.OTHER, TRADITIONAL), false,
                List.of("Words and Music:", "Traditional")),
            new CreditCase("an arrangement credits Sri Chinmoy",
                credited(BOB, LyricsSource.LYRICIST, BOB, true, false), false,
                List.of("Words and Music by", "Bob", "Arrangement by Sri Chinmoy")),
            new CreditCase("three roles of one person",
                credited(sri, LyricsSource.LYRICIST, sri, true, false), false,
                List.of("Words, Music and Arrangement by", "Sri Chinmoy")),
            new CreditCase("four roles of one person",
                credited(sri, LyricsSource.LYRICIST, sri, true, false), true,
                List.of("Words, Music, Arrangement and Translation by", "Sri Chinmoy")),
            new CreditCase("a translation credits Sri Chinmoy",
                credited(ALICE, LyricsSource.LYRICIST, BOB), true,
                List.of("Words by Alice", "Music by Bob", "Translation by Sri Chinmoy")),
            new CreditCase("roles of one person that are not neighbors share a credit",
                credited(sri, LyricsSource.LYRICIST, BOB), true,
                List.of("Words and Translation by Sri Chinmoy", "Music by Bob")),
            new CreditCase("an unofficial translation is not credited",
                credited(ALICE, LyricsSource.LYRICIST, BOB, false, true), true,
                List.of("Words by Alice", "Music by Bob")),
            new CreditCase("the roles of Sri Chinmoy after the words share a credit",
                credited(BOB, LyricsSource.LYRICIST, sri, true, false), true,
                List.of("Words by Bob", "Music, Arrangement and Translation by Sri Chinmoy")),
            new CreditCase("each line of a name is a line of the credit",
                credited(twoLines, LyricsSource.LYRICIST, BOB), false,
                List.of("Words by Alice", "Carol", "Music by Bob")),
            new CreditCase("each line of a shared name is below the heading",
                credited(twoLines, LyricsSource.LYRICIST, twoLines), false,
                List.of("Words and Music by", "Alice", "Carol"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sharedCreditCases")
    void testTheRolesOfOneNameShareACreditInRoleOrderAndTheNameStandsBelow(CreditCase testCase) {
        var lines = testCase.attribution().lines(testCase.hasTranslation());

        assertThat(lines.credits()).isEqualTo(testCase.expected());
    }

    static Stream<DetailCase> detailCases() {
        var fullDate = new PartialDate.YearMonthDay(YearMonth.of(WORDS_YEAR, Month.SEPTEMBER).atDay(DAY_OF_MONTH));
        var monthDate = new PartialDate.MonthOfYear(YearMonth.of(MUSIC_YEAR, Month.JANUARY));
        var noDate = PartialDate.EmptyDate.INSTANCE;

        return Stream.of(
            new DetailCase("no date and no place", undated(""), List.of()),
            new DetailCase("a place of only whitespace", undated(" \n "), List.of()),
            new DetailCase("a words date alone is labeled", dated(WORDS_DATE, noDate, ""), List.of("1975 (words)")),
            new DetailCase("a music date alone has no label", dated(noDate, MUSIC_DATE, ""), List.of("1976")),
            new DetailCase("two dates are labeled",
                dated(WORDS_DATE, MUSIC_DATE, ""), List.of("1975 (words) / 1976 (music)")),
            new DetailCase("equal dates are one date of the music",
                dated(MUSIC_DATE, MUSIC_DATE, ""), List.of("1976")),
            new DetailCase("a words date alone has the whole name of its month",
                dated(fullDate, noDate, ""), List.of("September 4, 1975 (words)")),
            new DetailCase("a music date alone has the whole name of its month",
                dated(noDate, monthDate, ""), List.of("January 1976")),
            new DetailCase("two dates have short names of their months",
                dated(fullDate, monthDate, ""), List.of("Sep 4, 1975 (words) / Jan 1976 (music)")),
            new DetailCase("a place alone", undated("New York"), List.of("New York")),
            new DetailCase("the date line is above the place",
                dated(noDate, MUSIC_DATE, "New York"), List.of("1976", "New York")),
            new DetailCase("each line of a place is a line, with no blank line",
                undated("New York\n\n  \nParis"), List.of("New York", "Paris"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("detailCases")
    void testTheDetailsAreTheDatesThenThePlace(DetailCase testCase) {
        assertThat(testCase.attribution().lines(false).details()).isEqualTo(testCase.expected());
    }
}
