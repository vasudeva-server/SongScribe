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
 * One articulation marking that a {@link NoteElement} holds.
 * <p>
 * An articulation does not know the note that holds it.
 */
public final class Articulation extends LineElement implements LineContent, IntrinsicHeight {

    private final ArticulationType type;

    public Articulation(ArticulationType type) {
        this.type = type;
    }

    /**
     * @return an articulation of the same type, with the same hand-placed offsets
     */
    public Articulation copy() {
        var copy = new Articulation(type);
        copy.copyBaseStateFrom(this);

        return copy;
    }

    public ArticulationType getType() {
        return type;
    }

    public double intrinsicWidthSs() {
        return type.intrinsicWidthSs();
    }

    @Override
    public double intrinsicHeightSs() {
        return type.intrinsicHeightSs();
    }
}
