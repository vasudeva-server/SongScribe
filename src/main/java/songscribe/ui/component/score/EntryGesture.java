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
 * The clicks at one place that the toolkit counts as one gesture. Once the first click makes an
 * entry, the later ones do nothing, so a double-click never enters twice or opens an editor on what
 * it entered. Event thread only.
 */
public final class EntryGesture {

    private static boolean taken = false;

    private EntryGesture() {
    }

    /** Call at each press whose click count is 1, before the press is handled. */
    static void begin() {
        taken = false;
    }

    /** Call before the edit, because an alert of the edit handles events while it is open. */
    public static void take() {
        taken = true;
    }

    static boolean isTaken() {
        return taken;
    }
}
