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
 * The space that a line keeps between two neighboring elements when nothing stretches or
 * compresses it.
 *
 * @param valueSs in staff spaces; the constructor throws {@link IllegalArgumentException} for a
 *     value too small to keep two elements apart, and for a value that is no number
 */
public record LineRest(double valueSs) {

    private static final double DEFAULT_SS = 2.0;
    private static final double MIN_SS = 1.0;

    public static final LineRest DEFAULT = new LineRest(DEFAULT_SS);

    public LineRest {
        if (!(valueSs >= MIN_SS)) {
            throw new IllegalArgumentException("A line rest is at least " + MIN_SS + " staff spaces, not " + valueSs);
        }
    }
}
