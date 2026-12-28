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

import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.StaffElement;
import songscribe.ui.edit.EditModeManager;

/**
 * An insertion of the preview element that its gate accepted and that has not landed yet.
 * Nothing is mutated until it lands.
 * <p>
 * Only {@link PreviewElementInserter} creates one, and only after the gate, so holding one is
 * proof the insertion may go ahead. It is valid until an element is next inserted into or removed
 * from the line; landing it after that inserts at an index the gate did not judge. It lands at
 * most once.
 */
public final class AcceptedInsertion<E extends StaffElement> {

    private final EditModeManager editMode;
    private final Line line;
    private final int index;
    private final E element;

    AcceptedInsertion(EditModeManager editMode, Line line, int index, E element) {
        this.editMode = editMode;
        this.line = line;
        this.index = index;
        this.element = element;
    }

    /**
     * The caller must hold a modification bracket.
     */
    public E land() {
        line.insertRun(index, List.of(element));
        editMode.elementWasPlaced(line, index);
        return element;
    }

    /**
     * Lands the note with no undo record and no repairs, which the returned insertion owes. No song
     * change follows, so discard the layout of the line, then place the preview.
     */
    public static ProvisionalInsertion landProvisionally(AcceptedInsertion<NoteElement> accepted) {
        var provisional = accepted.line.insertProvisionally(accepted.index, accepted.element);
        accepted.editMode.elementWasPlacedProvisionally(accepted.line, accepted.index);
        return provisional;
    }
}
