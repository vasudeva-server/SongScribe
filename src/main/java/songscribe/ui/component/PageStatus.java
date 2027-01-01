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

package songscribe.ui.component;

import songscribe.layout.PageNumbering;

/**
 * Which page of the score is in view, of how many. Page indexes count from 0.
 *
 * @param pageIndex the index of the current page
 * @param pageCount at least 1
 */
public record PageStatus(int pageIndex, int pageCount) {

    /** The number by which the user knows the page at {@code index}. */
    static int pageNumber(int index) {
        return PageNumbering.numberOf(index);
    }
}
