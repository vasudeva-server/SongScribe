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
import java.time.Year;
import java.time.YearMonth;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;

/**
 * A date known to some precision: nothing, a year, a year and month, or a full day.
 */
public sealed interface PartialDate {

    /** How many digits a year is written with. */
    int YEAR_DIGITS = 4;

    int FIRST_YEAR_WITHOUT_LEADING_ZERO = smallestNumberWithDigits(YEAR_DIGITS);

    int MAX_YEAR = smallestNumberWithDigits(YEAR_DIGITS + 1) - 1;

    /**
     * @param text surrounding whitespace is ignored
     * @return {@code null} when the text is not a year of {@value #YEAR_DIGITS} digits
     */
    static @Nullable Year parseYear(String text) {
        var stripped = text.strip();

        return stripped.matches("\\d{" + YEAR_DIGITS + "}") ? Year.of(Integer.parseInt(stripped)) : null;
    }

    /**
     * A day that the month does not have is dropped, which leaves the year and the month.
     */
    static Stated ofDayInMonth(YearMonth yearMonth, int day) {
        return yearMonth.isValidDay(day)
            ? new YearMonthDay(yearMonth.atDay(day))
            : new MonthOfYear(yearMonth);
    }

    private static int smallestNumberWithDigits(int digitCount) {
        final var decimalBase = 10;

        return (int) Math.pow(decimalBase, digitCount - 1);
    }

    private static void requireWritableYear(int year) {
        if (year < 0 || year > MAX_YEAR) {
            throw new IllegalArgumentException("Year out of range: " + year);
        }
    }

    enum EmptyDate implements PartialDate {
        INSTANCE
    }

    /**
     * A date that names at least a year. The year always has {@value PartialDate#YEAR_DIGITS} digits.
     */
    sealed interface Stated extends PartialDate {

        Year year();

        /**
         * {@value PartialDate#YEAR_DIGITS} digits, each of them 0 to 9 in every locale.
         */
        default String yearText() {
            return String.format(Locale.ROOT, "%0" + YEAR_DIGITS + "d", year().getValue());
        }

        /**
         * The digits are 0 to 9 in every locale, because the file reader accepts no others.
         * {@link FileDate#ofIsoText} is the inverse.
         */
        String isoDate();

        /**
         * The date as the score shows it: the year alone, such as "1975", the month and the year,
         * such as "September 1975", or the month, the day and the year, such as
         * "September 4, 1975". Every digit of the date is 0 to 9 in every locale.
         */
        String displayText(MonthStyle monthStyle);
    }

    record YearOnly(Year year) implements Stated {

        public YearOnly {
            requireWritableYear(year.getValue());
        }

        @Override
        public String isoDate() {
            return yearText();
        }

        @Override
        public String displayText(MonthStyle monthStyle) {
            return yearText();
        }
    }

    record MonthOfYear(YearMonth yearMonth) implements Stated {

        public MonthOfYear {
            requireWritableYear(yearMonth.getYear());
        }

        @Override
        public Year year() {
            return Year.of(yearMonth.getYear());
        }

        @Override
        public String isoDate() {
            return String.format(Locale.ROOT, "%s-%02d", yearText(), yearMonth.getMonthValue());
        }

        @Override
        public String displayText(MonthStyle monthStyle) {
            return Strings.get(Strings.DATE_MONTH_YEAR, monthStyle.nameOf(yearMonth.getMonth()), yearText());
        }
    }

    record YearMonthDay(LocalDate date) implements Stated {

        public YearMonthDay {
            requireWritableYear(date.getYear());
        }

        @Override
        public Year year() {
            return Year.of(date.getYear());
        }

        @Override
        public String isoDate() {
            return String.format(
                Locale.ROOT, "%s-%02d-%02d", yearText(), date.getMonthValue(), date.getDayOfMonth());
        }

        @Override
        public String displayText(MonthStyle monthStyle) {
            // The day goes to the pattern as text: MessageFormat writes a number with the digits of the
            // default locale, which would mix them with the 0 to 9 of the year.
            var dayText = String.format(Locale.ROOT, "%d", date.getDayOfMonth());

            return Strings.get(Strings.DATE_MONTH_DAY_YEAR, monthStyle.nameOf(date.getMonth()), dayText, yearText());
        }
    }
}
