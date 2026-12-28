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

import songscribe.engraving.StaffPosition;

/**
 * The up-or-down sense shared by a stem, a tie's curve, a tuplet bracket and a pitch move, and the
 * side of the staff that a mark is on: {@link #UP} above the staff, {@link #DOWN} below it.
 */
public enum Direction {
    UP,
    DOWN;

    public boolean isUp() {
        return this == UP;
    }

    public boolean isDown() {
        return this == DOWN;
    }

    public Direction opposite() {
        return this == UP ? DOWN : UP;
    }

    /** +1 for up, the sign in pitch and in a space where Y grows upward. Layout space takes {@link #ySign()}. */
    public int sign() {
        return this == UP ? 1 : -1;
    }

    /** The sign of a step in this direction in layout space and in staff positions, where Y grows downward. */
    public int ySign() {
        return -sign();
    }

    /** @return whether {@code position} is on the outer staff line of this side, or farther out */
    public boolean isAtOrBeyondStaffEdge(StaffPosition position) {
        return isUp() ? position.isAtOrAboveTopStaffLine() : position.isAtOrBelowBottomStaffLine();
    }
}
