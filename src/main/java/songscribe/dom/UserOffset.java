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
 * How far the user moved an element from the place layout gives it, on both axes. The drawn
 * position is the calculated position plus the offset.
 *
 * @param xSs in staff spaces, positive rightward
 * @param ySs in staff spaces, positive downward
 */
public record UserOffset(double xSs, double ySs) {

    public static final UserOffset NONE = new UserOffset(0, 0);

    public static UserOffset horizontal(double xSs) {
        return new UserOffset(xSs, 0);
    }

    public static UserOffset vertical(double ySs) {
        return new UserOffset(0, ySs);
    }
}
