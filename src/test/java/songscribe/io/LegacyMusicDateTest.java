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
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.PartialDate;
import songscribe.dom.SongFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.element;

/**
 * The music date that the legacy {@code .mssw} reader makes of the date line of a v1.0 document
 * and of the date tags of a later one, the dates that it drops because of the person, and what the
 * load reports of each.
 */
class LegacyMusicDateTest extends UnitTest {

    private static final String V1_0_DOCUMENT = """
        <?xml version="1.0" encoding="UTF-8"?>
        <composition version="1.0">
          <keys>0</keys>
          <keytype>FLATS</keytype>
          <songtitle>Untitled</songtitle>
          <rightinfo>Words and Music
        by Sri Chinmoy
        %s</rightinfo>
          <notes>
            <note type="CROTCHET">
              <staffposition>0</staffposition>
            </note>
          </notes>
        </composition>
        """;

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
            dateLine("January 4, 2006", new PartialDate.YearMonthDay(LocalDate.parse("2006-01-04"))),
            dateLine("January 2006", new PartialDate.YearMonth(YearMonth.parse("2006-01"))),
            dateLine("1995", new PartialDate.YearOnly(Year.parse("1995"))),
            dateLine("February 31, 1983", new PartialDate.YearMonth(YearMonth.parse("1983-02")),
                partKept("February 31, 1983")),
            dateLine("February 4th, 1983", new PartialDate.YearMonth(YearMonth.parse("1983-02")),
                partKept("February 4th, 1983")),
            dateLine("Spring, 1971", PartialDate.EmptyDate.INSTANCE, dropped("Spring, 1971")),
            tags("no date tag", "", PartialDate.EmptyDate.INSTANCE),
            tags("a full date", dateTags("2006", "1", "4"), new PartialDate.YearMonthDay(LocalDate.parse("2006-01-04"))),
            tags("a day the month does not have", dateTags("1983", "2", "31"),
                new PartialDate.YearMonth(YearMonth.parse("1983-02")), partKept("1983-2-31")),
            tags("a month that does not exist", dateTags("1983", "13", "4"),
                new PartialDate.YearOnly(Year.parse("1983")), partKept("1983-13-4")),
            tags("a year that is not four digits", element("year", "1970s"),
                PartialDate.EmptyDate.INSTANCE, dropped("1970s")),
            tags("a month and a day with no year", dateTags("", "2", "14"),
                PartialDate.EmptyDate.INSTANCE, dropped("?-2-14"))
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
                assertThat(success.song().getMetadata().attribution().date()).isEqualTo(testCase.expected());
                assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_REMOVED))
                    .isEqualTo(testCase.reasons());
            });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.io.PersonDateCase#all")
    void testADateOutOfTheYearsOfItsPersonIsDroppedAndReported(PersonDateCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve("person-date.mssw");
        Files.writeString(file, TAGGED_DOCUMENT.formatted(
            element("composer", testCase.composer()) +
            element("lyricist", testCase.lyricist()) +
            element("year", testCase.music()) +
            (testCase.words().isEmpty() ? "" : element("lyricsDate", testCase.words()))));

        assertThat(SongLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                var attribution = success.song().getMetadata().attribution();

                assertThat(attribution.date()).isEqualTo(testCase.expectedMusic());
                assertThat(attribution.wordsDate()).isEqualTo(testCase.expectedWords());
                assertThat(reasonsReportedUnder(success.report(), ChangeHeading.DATES_REMOVED))
                    .isEqualTo(testCase.reasons());
            });
    }

    private static DateCase dateLine(String line, PartialDate expected, ChangeReason... reasons) {
        return new DateCase("the line \"" + line + '"', V1_0_DOCUMENT.formatted(line), expected, List.of(reasons));
    }

    private static DateCase tags(String description, String tags, PartialDate expected, ChangeReason... reasons) {
        return new DateCase("tags: " + description, TAGGED_DOCUMENT.formatted(tags), expected, List.of(reasons));
    }

    private static String dateTags(String year, String month, String day) {
        return element("year", year) + element("month", month) + element("day", day);
    }

    private static ChangeReason dropped(String stated) {
        return new ChangeReason.NoDate(ChangeReason.DatedPart.MUSIC, stated);
    }

    private static ChangeReason partKept(String stated) {
        return new ChangeReason.DatePartKept(stated);
    }
}
