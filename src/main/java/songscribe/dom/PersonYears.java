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

/**
 * The years that a song by one person may be from.
 */
public enum PersonYears {
    /** The range of Sri Chinmoy alone, not of a name that holds a second person. */
    SRI_CHINMOY(1942, 2007),

    /** Every year that has four digits without a leading zero. */
    ANYONE_ELSE(1000, PartialDate.MAX_YEAR);

    private final int firstYear;
    private final int lastYear;

    PersonYears(int firstYear, int lastYear) {
        this.firstYear = firstYear;
        this.lastYear = lastYear;
    }

    public static PersonYears of(String person) {
        return Attribution.normalizePerson(person).equals(Attribution.SRI_CHINMOY) ? SRI_CHINMOY : ANYONE_ELSE;
    }

    public int firstYear() {
        return firstYear;
    }

    public int lastYear() {
        return lastYear;
    }

    public boolean contains(PartialDate date) {
        return switch (date) {
            case PartialDate.EmptyDate _ -> true;
            case PartialDate.YearOnly(var year) -> containsYear(year.getValue());
            case PartialDate.YearMonth(var yearMonth) -> containsYear(yearMonth.getYear());
            case PartialDate.YearMonthDay(var fullDate) -> containsYear(fullDate.getYear());
        };
    }

    private boolean containsYear(int year) {
        return year >= firstYear && year <= lastYear;
    }
}
