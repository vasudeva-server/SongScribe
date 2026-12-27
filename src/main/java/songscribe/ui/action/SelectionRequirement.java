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

package songscribe.ui.action;

/**
 * The number of selected elements that an action needs in order to be enabled.
 */
public enum SelectionRequirement {

    ANY_NUMBER,
    EMPTY,
    AT_LEAST_ONE,
    SINGLE,
    AT_MOST_ONE,
    MULTIPLE;

    boolean accepts(int rangeSize) {
        return switch (this) {
            case ANY_NUMBER -> true;
            case EMPTY -> rangeSize == 0;
            case AT_LEAST_ONE -> rangeSize > 0;
            case SINGLE -> rangeSize == 1;
            case AT_MOST_ONE -> rangeSize <= 1;
            case MULTIPLE -> rangeSize > 1;
        };
    }
}
