/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.dom;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The notes whose stems turn together, because one beam joins them or because no beam joins the
 * one note.
 */
public sealed interface StemGroup {

    record WholeBeam(Beam beam) implements StemGroup {}

    record SingleNote(NoteElement note) implements StemGroup {}

    /**
     * The groups of the notes of {@code elements} that accept a stem direction, and of the notes
     * that turn with them: a tie carries the turn only between notes that no beam joins. The ties
     * of the other notes of a beam are not followed, because those notes turn only as part of the
     * beam.
     *
     * @param elements elements that are each on a line
     */
    static Set<StemGroup> groupsOf(List<? extends StaffElement> elements) {
        var groups = new LinkedHashSet<StemGroup>();

        for (var element : elements) {
            if (element instanceof NoteElement note && note.acceptsStemDirection()) {
                groups.addAll(tiedGroupsTurningWith(note));
            }
        }

        return groups;
    }

    default Direction direction() {
        return switch (this) {
            case WholeBeam(var beam) -> beam.direction();
            case SingleNote(var note) -> note.direction();
        };
    }

    default List<NoteElement> notes() {
        return switch (this) {
            case WholeBeam(var beam) -> beam.members().stream().map(Beam.Member::note).toList();
            case SingleNote(var note) -> List.of(note);
        };
    }

    /**
     * The group of the note, and each group that its ties reach before the first one that does not
     * turn with it.
     */
    private static List<StemGroup> tiedGroupsTurningWith(NoteElement note) {
        var tiedNotes = note.tieChain().stream().filter(NoteElement::acceptsStemDirection).toList();
        var groups = tiedNotes.stream().map(StemGroup::of).toList();
        var noteIndex = tiedNotes.indexOf(note);
        var noteGroup = groups.get(noteIndex);
        var first = noteIndex;
        var last = noteIndex;

        while (first > 0 && noteGroup.turnsWith(groups.get(first - 1))) {
            first--;
        }

        while (last < groups.size() - 1 && noteGroup.turnsWith(groups.get(last + 1))) {
            last++;
        }

        return groups.subList(first, last + 1);
    }

    private static StemGroup of(NoteElement note) {
        var line = note.requireParentLine();
        var beam = line.spanRegistry().findBeamJoining(line.getElementIndex(note));

        return beam != null ? new WholeBeam(beam) : new SingleNote(note);
    }

    private boolean turnsWith(StemGroup tied) {
        return this instanceof SingleNote && tied instanceof SingleNote;
    }
}
