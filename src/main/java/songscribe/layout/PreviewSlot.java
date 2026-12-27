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

/**
 * Where on a line the preview of an element stands: on an element, or beside the elements.
 * <p>
 * A slot names indices of the line as it was when the slot was found, so it must be found again
 * after the line's elements change.
 */
public sealed interface PreviewSlot {

    /** The index of the element that the preview is on, or at which it would be inserted. */
    int index();

    record OnElement(int elementIndex) implements PreviewSlot {
        @Override
        public int index() {
            return elementIndex;
        }
    }

    record Beside(int insertionIndex) implements PreviewSlot {
        @Override
        public int index() {
            return insertionIndex;
        }
    }
}
