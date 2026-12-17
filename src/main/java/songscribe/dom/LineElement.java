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

package songscribe.dom;

/**
 * The root of everything drawn on or around a staff line: a {@link StaffElement} occupying a
 * column, what hangs on one — an {@link Articulation}, an {@link Attachment} — and a
 * {@link Span} joining two columns. What all of them share is the notator's manual offset from
 * wherever layout puts them. An element's position itself lives in the layout result, not on the
 * element.
 */
public abstract class LineElement {

    private UserOffset userOffset = UserOffset.NONE;

    public UserOffset getUserOffset() {
        return userOffset;
    }

    public void setUserOffset(UserOffset userOffset) {
        this.userOffset = userOffset;
    }

    public double getUserXOffsetSs() {
        return userOffset.xSs();
    }

    public double getUserYOffsetSs() {
        return userOffset.ySs();
    }

    /**
     * Every route that copies one element's state onto another ends up here, so a field added to
     * this class is carried by all of them and no route can omit it.
     */
    public final void copyBaseStateFrom(LineElement source) {
        userOffset = source.userOffset;
    }
}
