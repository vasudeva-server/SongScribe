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

import java.util.ArrayList;
import java.util.List;

import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementInsertion;

/**
 * An element on a line that no undo step records yet, and whose repairs are not made yet: grace
 * mode's grace note, which becomes part of an undo step only once it is paired with a host.
 *
 * <p>The insertion and the accidental states its chain walk decides are on the song from the
 * moment it lands, so the score shows them. It ends in exactly one of {@link #commit} and
 * {@link #abort}; until then the song holds a change that undo does not know about and that
 * repairs nothing around the element.
 */
public final class ProvisionalInsertion {

    private record SavedState(Line line, NoteElement.SavedAccidental saved) {}

    private final Line line;

    private final int index;

    private final StaffElement element;

    private final List<SavedState> savedStates = new ArrayList<>();

    /**
     * @param index the position {@code element} will occupy, {@code 0..}{@link Line#elementCount()}
     */
    ProvisionalInsertion(Line line, int index, StaffElement element) {
        this.line = line;
        this.index = index;
        this.element = element;

        var song = line.getSong();
        song.withoutMutationTracking(() -> line.addElement(index, element));

        // The suspended insertion ran no chain walk, so the element and every note its landing
        // reaches are still undecided. Each is stamped now, keeping what it held, so the commit
        // can record the restamp.
        var edit = ChainEdit.inserted(new Cursor(line.index(), index), List.of(element));

        for (var restamp : AccidentalChain.walk(song, edit)) {
            savedStates.add(new SavedState(restamp.line(), restamp.note().saveAccidentalState()));
            restamp.stamp();
        }
    }

    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

    public StaffElement element() {
        return element;
    }

    /**
     * Whether the element is a note that sounds the same pitch as the note after it on the line,
     * as {@link NoteElement#soundsSamePitchAs} defines it: a host it may not be paired with,
     * because the song deletes a grace note on its host's pitch ({@link SamePitchRule}).
     */
    public boolean soundsPitchOfNextNote() {
        return line.isSamePitchAsFollower(index);
    }

    /**
     * Whether the element is a note that would sound the same pitch as {@code host} once
     * {@code host} lands directly after it, pitched as the chain walk will decide it there: a host
     * it may not be paired with, because the song deletes a grace note on its host's pitch
     * ({@link SamePitchRule}).
     *
     * @param host a note in no line
     */
    public boolean soundsPitchOfHostToInsert(NoteElement host) {
        if (!(element instanceof NoteElement note)) {
            return false;
        }

        var landing = ProjectedEdit.inserting(line, index + 1, List.of(host));
        return note.soundsSamePitchAs(host, landing.decidedFor(host));
    }

    /**
     * Must be called inside a modification bracket, before any other change to the line. Undo of
     * that bracket then takes the element away, restores the accidental states its landing
     * decided, and restores the lyric chains and the glissando it broke.
     */
    public void commit() {
        // The element is already on the line, so the mutator is empty: the record exists only so
        // that undo removes the element and redo puts it back.
        line.applyChange(new ElementInsertion(line, index, element), () -> {});

        // The states the untracked walk decided are already on the notes, so the song's own walk
        // after that record changes nothing. Each is put back to what it replaced and recorded
        // from there, so undo restores the state the walk replaced, not the one it decided.
        for (var savedState : savedStates) {
            var saved = savedState.saved();
            var restampedLine = savedState.line();
            var decided = saved.note().saveAccidentalState();
            saved.restore();

            restampedLine.modifyElement(
                restampedLine.getElementIndex(saved.note()),
                ElementField.ACCIDENTAL,
                decided::restore
            );
        }

        line.repairNeighborsAfterUntrackedInsertion(index);
    }

    /**
     * Leaves the song as it was before the insertion, accidental states included, and leaves no
     * undo step.
     */
    public void abort() {
        var song = line.getSong();
        song.withoutMutationTracking(() -> line.removeElement(index));

        // The suspended removal ran no chain walk either, so the notes the landing restamped are
        // walked back the same way.
        AccidentalChain.walk(song, ChainEdit.removed(new Cursor(line.index(), index), List.of(element)))
            .forEach(AccidentalChain.Restamp::stamp);
    }
}
