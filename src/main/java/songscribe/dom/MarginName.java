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
 * What the user calls a margin of the page.
 */
public enum MarginName {
    TOP,
    BOTTOM,
    LEFT,
    RIGHT,
    /** The left margin of {@link PageMargins} when the margins are mirrored. */
    INSIDE,
    /** The right margin of {@link PageMargins} when the margins are mirrored. */
    OUTSIDE;

    public static MarginName of(MarginPosition position, MarginMirroring mirroring) {
        var isMirrored = mirroring != MarginMirroring.NONE;

        return switch (position) {
            case TOP -> TOP;
            case BOTTOM -> BOTTOM;
            case LEFT -> isMirrored ? INSIDE : LEFT;
            case RIGHT -> isMirrored ? OUTSIDE : RIGHT;
        };
    }
}
