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
import java.util.LinkedHashSet;
import java.util.List;

import songscribe.Strings;
import songscribe.engraving.StaffPosition;

/**
 * A pitch change that shows on its notes before it is recorded.
 *
 * <p>Until {@link #commit} the song holds staff positions that undo does not know about. A move that
 * the song keeps is one undo step across every line of the group. {@link #commit} is the last call
 * on a shift: after it, neither {@link #moveBy} nor {@link #commit} may be called, because each
 * distance is measured from where the notes stood before the move was recorded.
 */
public final class ProvisionalPitchShift {

    private record Start(NoteElement note, Line line, StaffPosition position) {}

    private final Song song;

    private final List<Start> starts;

    private int appliedDelta;

    private ProvisionalPitchShift(Song song, List<Start> starts) {
        this.song = song;
        this.starts = starts;
    }

    /**
     * @param notes not empty; each is in a line, and every line is in one song. Every note tied to one
     *     of them moves too, across lines.
     */
    public static ProvisionalPitchShift of(List<NoteElement> notes) {
        var movedNotes = new LinkedHashSet<NoteElement>();

        for (var note : notes) {
            movedNotes.addAll(note.tieChain());
        }

        var starts = new ArrayList<Start>(movedNotes.size());

        for (var note : movedNotes) {
            starts.add(new Start(note, note.requireParentLine(), note.getStaffPosition()));
        }

        return new ProvisionalPitchShift(starts.getFirst().line().getSong(), List.copyOf(starts));
    }

    private int clamp(int delta) {
        var minDelta = Integer.MIN_VALUE;
        var maxDelta = Integer.MAX_VALUE;

        for (var start : starts) {
            var startValue = start.position().value();
            minDelta = Math.max(minDelta, StaffPosition.MIN.value() - startValue);
            maxDelta = Math.min(maxDelta, StaffPosition.MAX.value() - startValue);
        }

        return Math.clamp(delta, minDelta, maxDelta);
    }

    /**
     * Records nothing, and leaves every accidental state as it is.
     *
     * @param delta a count of half spaces from each note's starting position, as
     *     {@link StaffPosition#value()} counts; limited, as one distance for the whole group, so that
     *     every note stays within {@link StaffPosition#MIN} and {@link StaffPosition#MAX}
     * @return whether the notes moved from where they stood before this call
     */
    public boolean moveBy(int delta) {
        var limitedDelta = clamp(delta);

        if (limitedDelta == appliedDelta) {
            return false;
        }

        appliedDelta = limitedDelta;

        for (var start : starts) {
            start.note().setStaffPosition(new StaffPosition(start.position().value() + limitedDelta));
        }

        return true;
    }

    /**
     * The distinct lines of all the notes that move, the tied ones included, in no particular order.
     */
    public List<Line> lines() {
        var lines = new LinkedHashSet<Line>();

        for (var start : starts) {
            lines.add(start.line());
        }

        return List.copyOf(lines);
    }

    /**
     * No modification bracket may be open.
     *
     * <p>Every note adopts the accidental the song decides at its new staff position. A shift whose
     * last {@link #moveBy} distance is zero records nothing and leaves no undo step. The same undo
     * step can delete a grace note that the move leaves at the pitch of its host, so a moved note can
     * be gone from its line. When the song refuses the move, every note is at its starting position
     * and there is no undo step.
     *
     * @return whether the song kept the move; {@link EditOutcome#ACCEPTED} also when the distance is
     *     zero
     */
    public EditOutcome commit() {
        if (appliedDelta == 0) {
            return EditOutcome.ACCEPTED;
        }

        return song.edit(OpName.of(Strings.ACTION_EDIT_OP_MOVE_NOTE), () -> {
            // Every note goes back before any move is recorded: a record's before-element is the
            // note as it stands when the record is made, and the chain walk run by an earlier
            // record reads the later notes where they really were.
            var landedPositions = new ArrayList<StaffPosition>(starts.size());

            for (var start : starts) {
                var note = start.note();
                landedPositions.add(note.getStaffPosition());
                note.setStaffPosition(start.position());
            }

            for (var i = 0; i < starts.size(); i++) {
                var start = starts.get(i);
                var note = start.note();
                var line = start.line();
                var landedPosition = landedPositions.get(i);

                line.write(
                        note,
                        new ElementWrite.SetStaffPosition(landedPosition),
                        new ElementWrite.Adopt());
            }
        });
    }
}
