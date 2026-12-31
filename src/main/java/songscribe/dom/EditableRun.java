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

import java.util.List;

/**
 * A run whose elements an edit inserts, replaces and deletes, with the repairs that the edit owes to the
 * elements around them. An edit written against this type makes the same steps on a line and on the
 * projection that predicts what they leave.
 */
interface EditableRun extends StaffElementRun {

    /**
     * @param element on this run
     */
    int indexOf(StaffElement element);

    /**
     * @param index in {@code 0..elementCount()}, where {@link #canInsertElementAt} is true
     */
    void insertRun(int index, List<? extends StaffElement> run);

    void setElement(int index, StaffElement element);

    void deleteRange(EffectiveRange effectiveRange);
}
