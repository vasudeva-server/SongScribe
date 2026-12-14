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

package songscribe.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;
import songscribe.dom.SongFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ChangeReason.DatedPart.MUSIC;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.element;

/**
 * The tags from which the legacy {@code .mssw} reader takes the date of the music, the text that it
 * quotes of them, and that the load reports a date that the song does not hold as stated.
 */
class LegacyMusicDateTest extends UnitTest {

    private static final String TAGGED_DOCUMENT = """
        <?xml version="1.0" encoding="UTF-8"?>
        <composition version="2.10">
          <keys>0</keys>
          <keytype>FLATS</keytype>
          <songtitle>Untitled</songtitle>
          %s
          <lines>
            <line>
              <notes>
                <note type="CROTCHET">
                  <staffposition>0</staffposition>
                </note>
                <note type="FINAL_DOUBLE_BARLINE">
                  <staffposition>0</staffposition>
                </note>
              </notes>
            </line>
          </lines>
          <view/>
        </composition>
        """;

    /**
     * @param reasons the reason of each entry that the load reports of a date
     */
    private record DateCase(String description, String document, PartialDate expected, List<ChangeReason> reasons) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DateCase> dateCases() {
        return Stream.of(
            tags("no date tag", "", PartialDate.EmptyDate.INSTANCE),
            tags("a full date", dateTags("2006", "1", "4"),
                new PartialDate.YearMonthDay(LocalDate.parse("2006-01-04"))),
            tags("a day with no month", element("year", "1983") + element("day", "4"),
                year("1983"), new ChangeReason.DatePartKept(MUSIC, "1983-?-4")),
            tags("a month and a day with no year", dateTags("", "2", "14"),
                PartialDate.EmptyDate.INSTANCE, new ChangeReason.NoDate(MUSIC, "?-2-14")),
            tags("a year out of the years of Sri Chinmoy", element("year", "2015"), PartialDate.EmptyDate.INSTANCE,
                new ChangeReason.DateOutOfRange(MUSIC, year("2015"), PersonYears.SRI_CHINMOY))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testTheMusicDateHoldsWhatIsADateAndTheLoadReportsWhatIsNot(DateCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve("music-date.mssw");
        Files.writeString(file, testCase.document());

        assertThat(SongLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                assertThat(success.song().getMetadata().attribution().musicDate()).isEqualTo(testCase.expected());
                assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_CHANGED))
                    .isEqualTo(testCase.reasons());
            });
    }

    private static DateCase tags(String description, String tags, PartialDate expected, ChangeReason... reasons) {
        return new DateCase("tags: " + description, TAGGED_DOCUMENT.formatted(tags), expected, List.of(reasons));
    }

    private static String dateTags(String year, String month, String day) {
        return element("year", year) + element("month", month) + element("day", day);
    }

    private static PartialDate.YearOnly year(String year) {
        return new PartialDate.YearOnly(Year.parse(year));
    }
}
