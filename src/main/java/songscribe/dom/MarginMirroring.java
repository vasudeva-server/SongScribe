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
 * Whether the left and the right margin change places from page to page, so that the inner margins of
 * two facing pages meet, and on which side the first page then lies.
 */
public enum MarginMirroring {
    NONE,
    FIRST_PAGE_RIGHT,
    FIRST_PAGE_LEFT;

    /**
     * @param pageIndex counts from 0
     * @return {@link PageSide#RIGHT_HAND} for every page with {@link #NONE}. Otherwise the pages
     *     alternate from the side of the first page.
     */
    public PageSide sideOf(int pageIndex) {
        var isOnSideOfFirstPage = pageIndex % 2 == 0;

        return switch (this) {
            case NONE -> PageSide.RIGHT_HAND;
            case FIRST_PAGE_RIGHT -> isOnSideOfFirstPage ? PageSide.RIGHT_HAND : PageSide.LEFT_HAND;
            case FIRST_PAGE_LEFT -> isOnSideOfFirstPage ? PageSide.LEFT_HAND : PageSide.RIGHT_HAND;
        };
    }
}
