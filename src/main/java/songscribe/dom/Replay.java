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

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementModification;

/**
 * The structural changes to lines and elements that undo and redo apply, which repair nothing:
 * the batch being replayed already holds every repair the edit made, as records of its own.
 *
 * <p>Valid only inside the body {@link Song#replay} hands it to. An edit that used one would skip
 * every repair the change needs.
 */
public final class Replay {

    private final Song song;

    Replay(Song song) {
        this.song = song;
    }

    public void insertElement(Line line, int index, StaffElement element) {
        line.addElement(index, element);
    }

    public void removeElements(Line line, ElementRange range) {
        line.removeRange(range);
    }

    public void replaceElement(Line line, int index, StaffElement element) {
        line.setElementStructurally(index, element);
    }

    /**
     * The element keeps its identity, so the records of the batch that name it stay valid, and so
     * does the selection.
     *
     * @param state the modification's {@link ElementModification#beforeElement()} on undo, or its
     *     {@link ElementModification#afterElement()} on redo
     */
    public void restoreElementState(ElementModification modification, StaffElement state) {
        var line = modification.line();
        line.applyChange(modification, () -> line.getElement(modification.index()).copyStateFrom(state));
    }

    public void insertLine(int index, Line line) {
        song.addLine(index, line);
    }

    public void removeLine(int index) {
        song.removeLine(index);
    }
}
