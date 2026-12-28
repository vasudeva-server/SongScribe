/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component.score;

/**
 * The interaction that a press on a line belongs to. The click that follows the press belongs to the
 * same interaction.
 */
public enum PressOwner {

    /** The press places a grace note, or is refused as one. */
    GRACE_NOTE,

    /** The press is for the host of a grace note that waits for one. */
    HOST,

    /** The press is for a pending placement. */
    PLACEMENT,

    ORDINARY
}
