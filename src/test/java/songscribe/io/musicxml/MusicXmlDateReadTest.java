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

package songscribe.io.musicxml;

import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReason.DatedPart;
import songscribe.dom.CreditedName;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.ATTR_TYPE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.CREATOR;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;

/**
 * The fields from which the MusicXML reader takes the date of the music and the date of the words, the
 * person whose years judge each one, and that the load reports a date that the song does not hold as
 * stated.
 */
class MusicXmlDateReadTest extends UnitTest {

    private static final String VALID_DATE = "1984-03-14";

    private static final String IMPOSSIBLE_DAY = "1983-02-31";

    private static final String IMPOSSIBLE_DAY_OUT_OF_RANGE = "2015-02-31";

    private static final String VIVEKANANDA = "Swami Vivekananda";

    /**
     * @param reasons the reason of each entry that the load reports of a date
     */
    private record DateCase(
        String description, String music, String words, PartialDate expectedMusic, PartialDate expectedWords,
        List<ChangeReason> reasons
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DateCase> dateCases() {
        var none = PartialDate.EmptyDate.INSTANCE;
        var valid = day(VALID_DATE);
        var changed = day("1983-02-28");

        return Stream.of(
            new DateCase("blank text states no date", "", "", none, none, List.of()),
            new DateCase("a music date with a day that does not exist", IMPOSSIBLE_DAY, VALID_DATE, changed, valid,
                List.of(new ChangeReason.DayChanged(DatedPart.MUSIC, IMPOSSIBLE_DAY, changed))),
            new DateCase("a words date with a day that does not exist", VALID_DATE, IMPOSSIBLE_DAY, valid, changed,
                List.of(new ChangeReason.DayChanged(DatedPart.WORDS, IMPOSSIBLE_DAY, changed))),
            new DateCase("two malformed dates", "1970s", "Spring", none, none,
                List.of(
                    new ChangeReason.NoDate(DatedPart.MUSIC, "1970s"),
                    new ChangeReason.NoDate(DatedPart.WORDS, "Spring"))),
            new DateCase("a day that does not exist, in a year out of range, gives one entry",
                IMPOSSIBLE_DAY_OUT_OF_RANGE, "", none, none,
                List.of(new ChangeReason.DateOutOfRange(
                    DatedPart.MUSIC, day("2015-02-28"), PersonYears.SRI_CHINMOY)))
        );
    }

    /**
     * @param music the year of the music
     * @param words the year of the words, or {@code ""} for a file that states none
     * @param reasons the reason of each entry that the load reports of a date
     */
    private record PersonDateCase(
        String description,
        String composer,
        String music,
        String lyricist,
        String words,
        PartialDate expectedMusic,
        PartialDate expectedWords,
        List<ChangeReason> reasons
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PersonDateCase> personDateCases() {
        var none = PartialDate.EmptyDate.INSTANCE;
        var musicFrom2015 = outOfSriChinmoysYears(DatedPart.MUSIC, "2015");

        return Stream.of(
            new PersonDateCase(
                "music by Sri Chinmoy from 2015",
                CreditedName.SRI_CHINMOY.text(), "2015", VIVEKANANDA, "", none, none, musicFrom2015),
            new PersonDateCase(
                "words with no lyricist from 1895, music by Sri Chinmoy from 1997",
                CreditedName.SRI_CHINMOY.text(), "1997", "", "1895", year("1997"), none,
                outOfSriChinmoysYears(DatedPart.WORDS, "1895")),
            new PersonDateCase(
                "words by Swami Vivekananda and music by Sri Chinmoy, both from 2015",
                CreditedName.SRI_CHINMOY.text(), "2015", VIVEKANANDA, "2015", none, year("2015"), musicFrom2015),
            new PersonDateCase(
                "words by Swami Vivekananda from 1895, music by Sri Chinmoy from 1997",
                CreditedName.SRI_CHINMOY.text(), "1997", VIVEKANANDA, "1895", year("1997"), year("1895"), List.of())
        );
    }

    private static PartialDate.YearOnly year(String year) {
        return new PartialDate.YearOnly(Year.parse(year));
    }

    private static List<ChangeReason> outOfSriChinmoysYears(DatedPart part, String stated) {
        return List.of(new ChangeReason.DateOutOfRange(part, year(stated), PersonYears.SRI_CHINMOY));
    }

    private static PartialDate.YearMonthDay day(String date) {
        return new PartialDate.YearMonthDay(LocalDate.parse(date));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testADateThatTheSongDoesNotHoldAsStatedIsReported(DateCase testCase) throws Exception {
        var success = parseResult(scoreWithDates("", testCase.music(), testCase.words()));
        var attribution = success.song().getMetadata().attribution();

        assertThat(attribution.music().credit().date()).isEqualTo(testCase.expectedMusic());
        assertThat(attribution.words().date()).isEqualTo(testCase.expectedWords());
        assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_CHANGED)).isEqualTo(testCase.reasons());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("personDateCases")
    void testEachDateIsJudgedByTheYearsOfItsOwnNameAndOneOutOfThemIsDroppedAndReported(PersonDateCase testCase)
        throws Exception {
        var creators =
            creator(CreatorType.COMPOSER, testCase.composer()) + creator(CreatorType.LYRICIST, testCase.lyricist());
        var success = parseResult(scoreWithDates(creators, testCase.music(), testCase.words()));
        var attribution = success.song().getMetadata().attribution();

        assertThat(attribution.music().credit().date()).isEqualTo(testCase.expectedMusic());
        assertThat(attribution.words().date()).isEqualTo(testCase.expectedWords());
        assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_CHANGED)).isEqualTo(testCase.reasons());
    }

    private static String creator(CreatorType type, String name) {
        return openTag(CREATOR, ATTR_TYPE, type.token()) + name + closeTag(CREATOR);
    }

    private static String scoreWithDates(String creators, String music, String words) {
        return scoreWithIdentification(
            creators,
            miscellaneousField(MiscellaneousField.COMPOSITION_DATE, music)
                + miscellaneousField(MiscellaneousField.LYRICS_DATE, words));
    }
}
