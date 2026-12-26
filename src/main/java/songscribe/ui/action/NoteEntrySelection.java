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

package songscribe.ui.action;

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;

/**
 * The part of the toolbar selection that describes the next element of note entry. The actions
 * must be initialized, as {@link Actions} requires.
 */
public final class NoteEntrySelection {

    private NoteEntrySelection() {}

    /**
     * Falls back to a default type when neither action group has a selection, because a delete
     * can leave both deselected, and edit mode would then have no preview element and no way to
     * recreate one.
     */
    public static StaffElement newElement() {
        var elementType = ElementType.CROTCHET;
        var durationAction = Actions.DURATION_ACTION_GROUP.getSelected();

        if (durationAction != null) {
            elementType = durationAction.getType();
        } else {
            var barAction = Actions.NON_DURATION_ACTION_GROUP.getSelected();

            if (barAction != null) {
                elementType = barAction.getType();
            }
        }

        return newElement(elementType);
    }

    /** In rest mode, a pitched note type gives its rest. */
    public static StaffElement newElement(ElementType elementType) {
        var type = elementType;

        if (Actions.REST_ACTION.isSelected() && elementType.isPitchedNote()) {
            type = elementType.toRest();
        }

        var element = type.newInstance();
        decorate(element);
        return element;
    }

    /**
     * Only a note and a rest can be decorated; a barline, a repeat, a breath mark and a key
     * change carry no dots, accidentals or articulations, and are left as they are.
     *
     * @param element on no line
     */
    public static void decorate(StaffElement element) {
        var dotAction = Actions.DOT_ACTION_GROUP.getSelected();
        var dots = dotAction != null ? dotAction.dots() : Dots.NONE;

        switch (element) {
            case NoteElement note -> ElementWrite.writeDetached(note, selectedNoteDecorations(dots));
            case RestElement rest -> ElementWrite.writeDetached(rest, new ElementWrite.SetDots<>(dots));
            default -> {
            }
        }
    }

    /**
     * @effects an element made afterwards has no dot, carries no accidental choice and no
     *     articulation
     */
    public static void clearNoteDecorations() {
        Actions.DOT_ACTION_GROUP.clearSelection();
        Actions.ACCIDENTAL_ACTION_GROUP.clearSelection();
        Actions.ACCENT_ACTION.setSelected(false);
        Actions.STACCATO_ACTION.setSelected(false);
    }

    private static List<ElementWrite<NoteElement>> selectedNoteDecorations(Dots dots) {
        var writes = new ArrayList<ElementWrite<NoteElement>>();
        writes.add(new ElementWrite.SetDots<>(dots));
        var accidentalAction = Actions.ACCIDENTAL_ACTION_GROUP.getSelected();

        if (accidentalAction != null) {
            writes.add(new ElementWrite.Choose(accidentalAction.getAccidental()));
        } else {
            writes.add(new ElementWrite.Adopt());
        }

        writes.add(new ElementWrite.ClearArticulations());

        if (Actions.ACCENT_ACTION.isSelected()) {
            writes.add(new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT)));
        }

        if (Actions.STACCATO_ACTION.isSelected()) {
            writes.add(new ElementWrite.PutArticulation(new Articulation(ArticulationType.STACCATO)));
        }

        return writes;
    }
}
