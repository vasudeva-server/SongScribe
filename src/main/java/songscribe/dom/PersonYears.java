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
    SRI_CHINMOY(1940, 2007),

    /** Every year that has four digits without a leading zero. */
    ANYONE_ELSE(1000, PartialDate.MAX_YEAR);

    private final int firstYear;
    private final int lastYear;

    PersonYears(int firstYear, int lastYear) {
        this.firstYear = firstYear;
        this.lastYear = lastYear;
    }

    /**
     * @param person a name, which may be raw text, as typed or read from storage
     * @return {@link #SRI_CHINMOY} for his name alone and for a blank name, which credits him;
     *     {@link #ANYONE_ELSE} for every other name, a name that holds Sri Chinmoy and another person
     *     included
     */
    public static PersonYears of(String person) {
        return Attribution.normalizePerson(person).equals(Attribution.SRI_CHINMOY) ? SRI_CHINMOY : ANYONE_ELSE;
    }

    public int firstYear() {
        return firstYear;
    }

    public int lastYear() {
        return lastYear;
    }

    /**
     * @return {@code true} when the year of {@code date} is one of {@link #firstYear()} to
     *     {@link #lastYear()}, both included, whatever its month and day; {@code true} for no date,
     *     because a song may have none
     */
    public boolean contains(PartialDate date) {
        return switch (date) {
            case PartialDate.EmptyDate _ -> true;
            case PartialDate.Stated stated -> {
                var year = stated.year().getValue();
                yield year >= firstYear && year <= lastYear;
            }
        };
    }
}
