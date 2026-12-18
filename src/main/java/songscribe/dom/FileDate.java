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

import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * The date that a song gets from what its file states, with what the song must tell the user when
 * the two differ. Immutable.
 */
public final class FileDate {

    public static final FileDate NONE = asStated(PartialDate.EmptyDate.INSTANCE);

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?$");

    /**
     * The parts of a date that a file states, unchecked.
     *
     * @param year  blank when the file states no year
     * @param month {@code null} when the file states no month
     * @param day   {@code null} when the file states no day
     */
    public record Parts(String year, @Nullable Integer month, @Nullable Integer day) {

        /** The place of a year or a month that the file does not state, in the text of a date. */
        public static final String UNSTATED_PART = "?";

        private String text() {
            var statedYear = year.strip();

            if (month == null && day == null) {
                return statedYear;
            }

            var texts = new ArrayList<String>();
            texts.add(statedYear.isEmpty() ? UNSTATED_PART : statedYear);
            texts.add(month == null ? UNSTATED_PART : month.toString());

            if (day != null) {
                texts.add(day.toString());
            }

            return String.join("-", texts);
        }
    }

    private final PartialDate date;
    private final @Nullable Function<ChangeReason.DatedPart, ChangeReason.OfDate> reason;

    private FileDate(PartialDate date, @Nullable Function<ChangeReason.DatedPart, ChangeReason.OfDate> reason) {
        this.date = date;
        this.reason = reason;
    }

    private static FileDate asStated(PartialDate date) {
        return new FileDate(date, null);
    }

    private static FileDate partKept(PartialDate kept, String stated) {
        return new FileDate(kept, part -> new ChangeReason.DatePartKept(part, stated));
    }

    private static FileDate notADate(String stated) {
        return new FileDate(PartialDate.EmptyDate.INSTANCE, part -> new ChangeReason.NoDate(part, stated));
    }

    /**
     * <ul>
     *     <li>Parts with no year, no month and no day give no date, and no change to report. A year
     *         of only whitespace counts as no year.
     *     <li>A month or a day with no year, or a year that is not four digits, gives no date, and the
     *         report that the text is not a date. Whitespace around the year is ignored.
     *     <li>A month that is not 1 to 12, or a day with no month, gives the year alone, and the
     *         report that a part was kept.
     *     <li>A day of zero or less gives the year and the month, and the report that a part was
     *         kept.
     *     <li>A day after the last day of the month in that year gives that last day, and the report
     *         that the day was changed.
     *     <li>All other parts give the date they name, and no change to report.
     * </ul>
     *
     * <p>A report quotes the stated parts joined by hyphens, with {@value Parts#UNSTATED_PART} for a
     * year or a month that is not stated before a part that is.
     *
     * <p>The years of a person are not judged.
     */
    public static FileDate from(Parts parts) {
        var stated = parts.text();

        return stated.isEmpty() ? NONE : from(parts, stated);
    }

    /**
     * @param parts  states at least one part
     * @param stated the whole date as the user is told about it
     */
    private static FileDate from(Parts parts, String stated) {
        var year = PartialDate.parseYear(parts.year());

        if (year == null) {
            return notADate(stated);
        }

        var month = parts.month();
        var day = parts.day();

        if (month == null && day == null) {
            return asStated(new PartialDate.YearOnly(year));
        }

        if (month == null || !ChronoField.MONTH_OF_YEAR.range().isValidValue(month)) {
            return partKept(new PartialDate.YearOnly(year), stated);
        }

        var yearMonth = year.atMonth(month);

        if (day == null) {
            return asStated(new PartialDate.MonthOfYear(yearMonth));
        }

        if (day <= 0) {
            return partKept(new PartialDate.MonthOfYear(yearMonth), stated);
        }

        if (yearMonth.isValidDay(day)) {
            return asStated(new PartialDate.YearMonthDay(yearMonth.atDay(day)));
        }

        var lastDay = new PartialDate.YearMonthDay(yearMonth.atEndOfMonth());

        return new FileDate(lastDay, part -> new ChangeReason.DayChanged(part, stated, lastDay));
    }

    /**
     * Converts text of the form {@code YYYY}, {@code YYYY-MM} or {@code YYYY-MM-DD} as
     * {@link #from(Parts)} converts its parts, but a report quotes the text itself. Blank text gives no
     * date, and no change to report. Text of any other form gives no date, and the report that it is
     * not a date.
     *
     * @param stated the whole text, as the file states it
     * @invariant for every {@link PartialDate.Stated} date in the years of a person,
     *     {@code ofIsoText(date.isoDate())} gives that date, and no change to report
     */
    public static FileDate ofIsoText(String stated) {
        if (stated.isBlank()) {
            return NONE;
        }

        var matcher = ISO_DATE_PATTERN.matcher(stated);

        if (!matcher.matches()) {
            return notADate(stated);
        }

        return from(new Parts(matcher.group(1), numberOf(matcher.group(2)), numberOf(matcher.group(3))), stated);
    }

    private static @Nullable Integer numberOf(@Nullable String digits) {
        return digits == null ? null : Integer.valueOf(digits);
    }

    /**
     * @param years those of the person whom the song credits with {@code part}
     * @param part  what the date is the date of
     * @return no date when the year is out of {@code years}
     * @effects {@code report} gets at most one entry: that the year is out of range when it is, and
     *     otherwise the entry for what the file states and the date does not hold, if there is one
     */
    PartialDate dateWithin(PersonYears years, ChangeReason.DatedPart part, Consumer<RecordedChange> report) {
        if (date instanceof PartialDate.Stated stated && !years.contains(stated)) {
            report.accept(RecordedChange.dateChanged(new ChangeReason.DateOutOfRange(part, stated, years)));

            return PartialDate.EmptyDate.INSTANCE;
        }

        if (reason != null) {
            report.accept(RecordedChange.dateChanged(reason.apply(part)));
        }

        return date;
    }
}
