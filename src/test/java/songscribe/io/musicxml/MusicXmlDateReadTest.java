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

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.PartialDate;
import songscribe.io.PersonDateCase;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.ATTR_TYPE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_ENCODING;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * The MusicXML reader drops a date that it cannot read, that does not exist, or whose year is out of
 * the range of its person, and the load reports it, for the date of the music and for the date of the words.
 */
class MusicXmlDateReadTest extends UnitTest {

    private static final String CREATOR = "creator";
    private static final String MISCELLANEOUS = "miscellaneous";
    private static final String MISCELLANEOUS_FIELD = "miscellaneous-field";

    private static final String VALID_DATE = "1983-02-28";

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
        var valid = requireNonNull(PartialDate.parseIsoDate(VALID_DATE));

        return Stream.of(
            new DateCase("blank text states no date", "", "", none, none, List.of()),
            new DateCase("a music date that does not exist", "1983-02-31", VALID_DATE, none, valid,
                List.of(new ChangeReason.NoDate(ChangeReason.DatedPart.MUSIC, "1983-02-31"))),
            new DateCase("a words date that does not exist", VALID_DATE, "1983-02-31", valid, none,
                List.of(new ChangeReason.NoDate(ChangeReason.DatedPart.WORDS, "1983-02-31"))),
            new DateCase("two malformed dates", "1970s", "Spring", none, none,
                List.of(
                    new ChangeReason.NoDate(ChangeReason.DatedPart.MUSIC, "1970s"),
                    new ChangeReason.NoDate(ChangeReason.DatedPart.WORDS, "Spring")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testADateThatCannotBeReadIsDroppedAndReported(DateCase testCase) throws Exception {
        var success = parseResult(scoreWithDates("", testCase.music(), testCase.words()));
        var attribution = success.song().getMetadata().attribution();

        assertThat(attribution.date()).isEqualTo(testCase.expectedMusic());
        assertThat(attribution.wordsDate()).isEqualTo(testCase.expectedWords());
        assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_REMOVED)).isEqualTo(testCase.reasons());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.io.PersonDateCase#all")
    void testADateOutOfTheYearsOfItsPersonIsDroppedAndReported(PersonDateCase testCase) throws Exception {
        var creators =
            creator(CreatorType.COMPOSER, testCase.composer()) + creator(CreatorType.LYRICIST, testCase.lyricist());
        var success = parseResult(scoreWithDates(creators, testCase.music(), testCase.words()));
        var attribution = success.song().getMetadata().attribution();

        assertThat(attribution.date()).isEqualTo(testCase.expectedMusic());
        assertThat(attribution.wordsDate()).isEqualTo(testCase.expectedWords());
        assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_REMOVED)).isEqualTo(testCase.reasons());
    }

    private static String creator(CreatorType type, String name) {
        return openTag(CREATOR, ATTR_TYPE, type.token()) + name + closeTag(CREATOR);
    }

    private static String scoreWithDates(String creators, String music, String words) {
        var identification =
            openTag(IDENTIFICATION) +
            creators +
            SOFTWARE_ENCODING +
            openTag(MISCELLANEOUS) +
            field(MiscellaneousField.COMPOSITION_DATE, music) +
            field(MiscellaneousField.LYRICS_DATE, words) +
            closeTag(MISCELLANEOUS) +
            closeTag(IDENTIFICATION);

        return scoreWithMeasureBody(middleCEighth()).replace(SOFTWARE_IDENTIFICATION, identification);
    }

    private static String field(MiscellaneousField field, String text) {
        return openTag(MISCELLANEOUS_FIELD, "name", field.token()) + text + closeTag(MISCELLANEOUS_FIELD);
    }
}
