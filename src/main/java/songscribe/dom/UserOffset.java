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
 * How far the user moved a mark from the place layout gives it, on both axes. The drawn
 * position is the calculated position plus the offset.
 *
 * @param xSs positive rightward
 * @param ySs positive downward
 */
public record UserOffset(Ss xSs, Ss ySs) {

    private static final Ss NO_SHIFT = new Ss(0);

    public static final UserOffset NONE = new UserOffset(NO_SHIFT, NO_SHIFT);

    public static UserOffset vertical(Ss ySs) {
        return new UserOffset(NO_SHIFT, ySs);
    }
}
