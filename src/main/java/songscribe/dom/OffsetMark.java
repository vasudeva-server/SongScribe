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
 * A mark that stands on an element of a line or spans several, with the distance that the user
 * moved it from where layout puts it. Its position itself is in the layout result.
 */
public abstract sealed class OffsetMark permits Attachment, Articulation, Span {

    private UserOffset userOffset = UserOffset.NONE;

    public UserOffset getUserOffset() {
        return userOffset;
    }

    /**
     * Layout does not move a {@link Beam}, and MusicXML has no position for one, so a save drops
     * its offset.
     */
    public void setUserOffset(UserOffset userOffset) {
        this.userOffset = userOffset;
    }

    /**
     * Every route that copies one mark's state onto another ends up here, so a field added to
     * this class is carried by all of them and no route can omit it.
     */
    public final void copyBaseStateFrom(OffsetMark source) {
        userOffset = source.userOffset;
    }
}
