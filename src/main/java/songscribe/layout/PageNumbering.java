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

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/** Which songs show the number of each of their pages. */
public enum PageNumbering {

    SONGS_OF_SEVERAL_PAGES,

    EVERY_SONG;

    public static PageNumbering fromPreference() {
        return Prefs.get(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS) ? EVERY_SONG : SONGS_OF_SEVERAL_PAGES;
    }

    /**
     * The number by which the user knows a page, on the screen and on paper.
     *
     * @param pageIndex counts from 0
     */
    public static int numberOf(int pageIndex) {
        return pageIndex + 1;
    }

    public boolean isShownInSongOf(int pageCount) {
        return this == EVERY_SONG || pageCount > 1;
    }
}
