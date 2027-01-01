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

package songscribe.layout;

/** Whether the pages of a song show all that the song, or one item of it, holds. */
public enum ContentFit {

    FITS,

    /**
     * A staff line is wider than the staff, the title or the subtitle has more lines than it can show, a
     * text passes a side of the printable area, or a staff line or a row of text passes the bottom of the
     * content area.
     */
    CUT;

    /** @return the fit of two things together, which is {@link #CUT} when that of either is */
    ContentFit and(ContentFit other) {
        return this == CUT ? CUT : other;
    }
}
