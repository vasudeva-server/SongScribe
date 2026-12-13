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

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Year;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * A date known to some precision: nothing, a year, a year and month, or a full day.
 *
 * <p>The year always has four digits.
 */
public sealed interface PartialDate {

    int MAX_YEAR = 9999;

    Pattern ISO_DATE_PATTERN = Pattern.compile("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?$");

    /**
     * Four digits, or {@code ""} for {@link EmptyDate}.
     */
    String yearText();

    /**
     * {@link #parseIsoDate} is the inverse, except that it refuses the {@code ""} of
     * {@link EmptyDate}.
     */
    String isoDate();

    /**
     * Returns {@code null} when the string is malformed or names a date that does not exist.
     */
    static @Nullable PartialDate parseIsoDate(String str) {
        var matcher = ISO_DATE_PATTERN.matcher(str);

        if (!matcher.matches()) {
            return null;
        }

        var year = Year.of(Integer.parseInt(matcher.group(1)));
        var monthGroup = matcher.group(2);
        var dayGroup = matcher.group(3);

        if (monthGroup == null) {
            return new YearOnly(year);
        }

        try {
            var yearMonth = year.atMonth(Integer.parseInt(monthGroup));

            return dayGroup == null
                ? new YearMonth(yearMonth)
                : new YearMonthDay(yearMonth.atDay(Integer.parseInt(dayGroup)));
        } catch (DateTimeException e) {
            return null;
        }
    }

    /**
     * Surrounding whitespace is ignored. Returns {@code null} when the text is not a year of four
     * digits.
     */
    static @Nullable Year parseYear(String text) {
        return parseIsoDate(text.strip()) instanceof YearOnly(var year) ? year : null;
    }

    /**
     * A day that the month does not have is dropped, which leaves the year and the month.
     */
    static PartialDate ofDayInMonth(java.time.YearMonth yearMonth, int day) {
        return yearMonth.isValidDay(day)
            ? new YearMonthDay(yearMonth.atDay(day))
            : new YearMonth(yearMonth);
    }

    private static void requireFourDigitYear(int year) {
        if (year < 0 || year > MAX_YEAR) {
            throw new IllegalArgumentException("Year out of range: " + year);
        }
    }

    private static String yearText(int year) {
        return String.format("%04d", year);
    }

    enum EmptyDate implements PartialDate {
        INSTANCE;

        @Override
        public String yearText() {
            return "";
        }

        @Override
        public String isoDate() {
            return "";
        }
    }

    record YearOnly(Year year) implements PartialDate {

        public YearOnly {
            requireFourDigitYear(year.getValue());
        }

        @Override
        public String yearText() {
            return PartialDate.yearText(year.getValue());
        }

        @Override
        public String isoDate() {
            return yearText();
        }
    }

    record YearMonth(java.time.YearMonth yearMonth) implements PartialDate {

        public YearMonth {
            requireFourDigitYear(yearMonth.getYear());
        }

        @Override
        public String yearText() {
            return PartialDate.yearText(yearMonth.getYear());
        }

        @Override
        public String isoDate() {
            return String.format("%s-%02d", yearText(), yearMonth.getMonthValue());
        }
    }

    record YearMonthDay(LocalDate date) implements PartialDate {

        public YearMonthDay {
            requireFourDigitYear(date.getYear());
        }

        @Override
        public String yearText() {
            return PartialDate.yearText(date.getYear());
        }

        @Override
        public String isoDate() {
            return String.format("%s-%02d-%02d", yearText(), date.getMonthValue(), date.getDayOfMonth());
        }
    }
}
