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
 * A document whose beat changes take the speed out of the range of {@link QuarterNotesPerMinute}.
 */
public final class SpeedOutOfRangeException extends RefusedSongException {

    private final ElementLocation location;

    SpeedOutOfRangeException(ElementLocation location) {
        super(
            "the speed leaves its range at line " + (location.lineIndex() + 1) +
            ", element " + (location.elementIndex() + 1));
        this.location = location;
    }

    /**
     * @return the first element, in song order, whose mark takes the speed out of range
     */
    public ElementLocation location() {
        return location;
    }
}
