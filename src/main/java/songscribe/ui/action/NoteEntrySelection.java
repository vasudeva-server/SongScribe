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
import songscribe.dom.ElementWrite;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.ui.edit.EntryChoices;

/**
 * Makes the element that the next click in the score enters.
 */
public final class NoteEntrySelection {

    private NoteEntrySelection() {}

    /**
     * A note has the chosen dots, accidental and articulations, and no others. A rest has the chosen
     * dots. Any other element has none of them.
     *
     * @return an element on no line; in rest mode, a pitched note type gives its rest
     */
    public static StaffElement newElement(EntryChoices choices) {
        var type = choices.type();

        if (choices.restMode() && type.isPitchedNote()) {
            type = type.toRest();
        }

        var element = type.newInstance();
        decorate(element, choices);
        return element;
    }

    // Only a note and a rest can be decorated: a barline, a repeat and a breath mark carry no dots,
    // accidentals or articulations.
    private static void decorate(StaffElement element, EntryChoices choices) {
        switch (element) {
            case NoteElement note -> ElementWrite.writeDetached(note, noteDecorations(choices));
            case RestElement rest ->
                ElementWrite.writeDetached(rest, new ElementWrite.SetDots(choices.dots()));
            default -> {
            }
        }
    }

    private static List<ElementWrite<? super NoteElement>> noteDecorations(EntryChoices choices) {
        var writes = new ArrayList<ElementWrite<? super NoteElement>>();
        writes.add(new ElementWrite.SetDots(choices.dots()));
        var accidental = choices.accidental();
        writes.add(accidental != null ? new ElementWrite.Choose(accidental) : new ElementWrite.Adopt());

        for (var articulation : choices.articulations()) {
            writes.add(new ElementWrite.PutArticulation(new Articulation(articulation)));
        }

        return writes;
    }
}
