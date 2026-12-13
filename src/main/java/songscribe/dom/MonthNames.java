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
 * The name of each month, as the user reads it.
 */
public final class MonthNames {

    private MonthNames() {
    }

    public static String nameOf(Month month) {
        return Strings.get(switch (month) {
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
        });
    }
}
