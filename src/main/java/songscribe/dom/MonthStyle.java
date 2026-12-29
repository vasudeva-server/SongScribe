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

import songscribe.Strings;

/**
 * How the name of a month is written for the user.
 */
public enum MonthStyle {
    /** The whole name, such as "September". */
    FULL {
        @Override
        public String nameOf(Month month) {
            var key = switch (month) {
                case JANUARY -> Strings.MONTH_JANUARY;
                case FEBRUARY -> Strings.MONTH_FEBRUARY;
                case MARCH -> Strings.MONTH_MARCH;
                case APRIL -> Strings.MONTH_APRIL;
                case MAY -> Strings.MONTH_MAY;
                case JUNE -> Strings.MONTH_JUNE;
                case JULY -> Strings.MONTH_JULY;
                case AUGUST -> Strings.MONTH_AUGUST;
                case SEPTEMBER -> Strings.MONTH_SEPTEMBER;
                case OCTOBER -> Strings.MONTH_OCTOBER;
                case NOVEMBER -> Strings.MONTH_NOVEMBER;
                case DECEMBER -> Strings.MONTH_DECEMBER;
            };

            return key.get();
        }
    },

    /** Three letters with no period, such as "Sep". */
    SHORT {
        @Override
        public String nameOf(Month month) {
            var key = switch (month) {
                case JANUARY -> Strings.MONTH_SHORT_JANUARY;
                case FEBRUARY -> Strings.MONTH_SHORT_FEBRUARY;
                case MARCH -> Strings.MONTH_SHORT_MARCH;
                case APRIL -> Strings.MONTH_SHORT_APRIL;
                case MAY -> Strings.MONTH_SHORT_MAY;
                case JUNE -> Strings.MONTH_SHORT_JUNE;
                case JULY -> Strings.MONTH_SHORT_JULY;
                case AUGUST -> Strings.MONTH_SHORT_AUGUST;
                case SEPTEMBER -> Strings.MONTH_SHORT_SEPTEMBER;
                case OCTOBER -> Strings.MONTH_SHORT_OCTOBER;
                case NOVEMBER -> Strings.MONTH_SHORT_NOVEMBER;
                case DECEMBER -> Strings.MONTH_SHORT_DECEMBER;
            };

            return key.get();
        }
    };

    public abstract String nameOf(Month month);
}
