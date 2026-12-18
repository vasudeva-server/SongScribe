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
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason.DatedPart;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The date that {@link FileDate} makes of what a file states, and the reason that it gives when the
 * two differ.
 */
class FileDateTest extends UnitTest {

    private static final PartialDate NO_DATE = PartialDate.EmptyDate.INSTANCE;

    /** Years that contain each date here, so no case is out of range. */
    private static final PersonYears YEARS = PersonYears.ANYONE_ELSE;

    private static final int FEBRUARY = Month.FEBRUARY.getValue();
    private static final int DAY_IN_FEBRUARY = 14;

    private final Locale originalLocale = Locale.getDefault();

    /**
     * @param reason the reason for one part of the song, or {@code null} for a date with no change
     */
    private record DateCase(
        String description,
        FileDate fileDate,
        PartialDate expected,
        @Nullable Function<DatedPart, ChangeReason> reason
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DateCase> dateCases() {
        return Stream.of(
            text("", NO_DATE, null),
            text("  ", NO_DATE, null),
            text("1970s", NO_DATE, notADate("1970s")),
            text("Spring, 1971", NO_DATE, notADate("Spring, 1971")),
            text("198", NO_DATE, notADate("198")),
            text("19830", NO_DATE, notADate("19830")),
            text("1983-2", NO_DATE, notADate("1983-2")),
            text("1983-00", year("1983"), partKept("1983-00")),
            text("1983-13", year("1983"), partKept("1983-13")),
            text("1983-13-04", year("1983"), partKept("1983-13-04")),
            text("1983-02-31", day("1983-02-28"), dayChanged("1983-02-31", "1983-02-28")),
            text("1983-02-29", day("1983-02-28"), dayChanged("1983-02-29", "1983-02-28")),
            text("1984-02-31", day("1984-02-29"), dayChanged("1984-02-31", "1984-02-29")),
            text("1983-04-31", day("1983-04-30"), dayChanged("1983-04-31", "1983-04-30")),
            text("1983-02-00", month("1983-02"), partKept("1983-02-00")),
            parts("no part", new FileDate.Parts("", null, null), NO_DATE, null),
            parts("a year of only spaces", new FileDate.Parts("  ", null, null), NO_DATE, null),
            parts("a year with spaces around it", new FileDate.Parts(" 1983 ", null, null), year("1983"), null),
            parts("a month and a day with no year",
                new FileDate.Parts("", FEBRUARY, DAY_IN_FEBRUARY), NO_DATE, notADate("?-2-14")),
            parts("a year that is not four digits, with a month",
                new FileDate.Parts("83", FEBRUARY, null), NO_DATE, notADate("83-2")),
            parts("a day with no month",
                new FileDate.Parts("1983", null, DAY_IN_FEBRUARY), year("1983"), partKept("1983-?-14")),
            parts("a negative day",
                new FileDate.Parts("1983", FEBRUARY, -1), month("1983-02"), partKept("1983-2--1"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dateCases")
    void testTheDateHoldsWhatIsADateAndTheReasonNamesWhatIsNot(DateCase testCase) {
        var fileDate = testCase.fileDate();
        var reason = testCase.reason();

        for (var part : DatedPart.values()) {
            var changes = new ArrayList<RecordedChange>();

            assertThat(fileDate.dateWithin(YEARS, part, changes::add)).isEqualTo(testCase.expected());
            assertThat(changes).extracting(RecordedChange::reason)
                .isEqualTo(reason == null ? List.of() : List.of(reason.apply(part)));
        }
    }

    static Stream<PartialDate.Stated> statedDates() {
        return Stream.of(
            year("1983"),
            month("1983-02"),
            day("1983-02-28"),
            day("1984-02-29")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statedDates")
    void testOfIsoTextIsTheInverseOfIsoDate(PartialDate.Stated date) {
        var fileDate = FileDate.ofIsoText(date.isoDate());

        var changes = new ArrayList<RecordedChange>();

        assertThat(fileDate.dateWithin(YEARS, DatedPart.MUSIC, changes::add)).isEqualTo(date);
        assertThat(changes).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statedDates")
    void testOfIsoTextIsTheInverseOfIsoDateInALocaleWithItsOwnDigits(PartialDate.Stated date) {
        Locale.setDefault(Locale.forLanguageTag(PartialDateTest.LOCALE_WITH_OWN_DIGITS));

        testOfIsoTextIsTheInverseOfIsoDate(date);
    }

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(originalLocale);
    }

    private static DateCase text(
        String stated, PartialDate expected, @Nullable Function<DatedPart, ChangeReason> reason
    ) {
        return new DateCase("the text \"" + stated + '"', FileDate.ofIsoText(stated), expected, reason);
    }

    private static DateCase parts(
        String description,
        FileDate.Parts parts,
        PartialDate expected,
        @Nullable Function<DatedPart, ChangeReason> reason
    ) {
        return new DateCase("parts: " + description, FileDate.from(parts), expected, reason);
    }

    private static PartialDate.YearOnly year(String year) {
        return new PartialDate.YearOnly(Year.parse(year));
    }

    private static PartialDate.MonthOfYear month(String month) {
        return new PartialDate.MonthOfYear(YearMonth.parse(month));
    }

    private static PartialDate.YearMonthDay day(String date) {
        return new PartialDate.YearMonthDay(LocalDate.parse(date));
    }

    private static Function<DatedPart, ChangeReason> notADate(String stated) {
        return part -> new ChangeReason.NoDate(part, stated);
    }

    private static Function<DatedPart, ChangeReason> partKept(String stated) {
        return part -> new ChangeReason.DatePartKept(part, stated);
    }

    private static Function<DatedPart, ChangeReason> dayChanged(String stated, String changed) {
        return part -> new ChangeReason.DayChanged(part, stated, day(changed));
    }
}
