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
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;

import songscribe.Strings;
import songscribe.engraving.StaffPosition;
import songscribe.message.mutation.ElementField;

/**
 * A pitch change that a drag shows before it is recorded.
 *
 * <p>The staff positions move on the notes at once, so the score shows them; the accidental
 * states stay as they are until {@link #commit}, where the song decides them. It ends in
 * {@link #commit}; until then the song holds staff positions that undo does not know about.
 * {@link #commit} is one undo step across every line of the group.
 */
public final class ProvisionalPitchShift {

    private static final EnumSet<ElementField> PITCH_AND_ACCIDENTAL =
        EnumSet.of(ElementField.PITCH, ElementField.ACCIDENTAL);

    private record Start(NoteElement note, Line line, StaffPosition position) {}

    private final Song song;

    private final List<Start> starts;

    private ProvisionalPitchShift(Song song, List<Start> starts) {
        this.song = song;
        this.starts = starts;
    }

    /**
     * @param notes not empty; each is in a line, and every line is in one song
     */
    public static ProvisionalPitchShift of(List<NoteElement> notes) {
        var starts = new ArrayList<Start>(notes.size());

        for (var note : notes) {
            starts.add(new Start(note, note.requireParentLine(), note.getStaffPosition()));
        }

        return new ProvisionalPitchShift(starts.getFirst().line().getSong(), List.copyOf(starts));
    }

    /**
     * @param delta a count of half spaces, as {@link StaffPosition#value()} counts
     * @return {@code delta} limited so that every note stays within {@link StaffPosition#MIN} and
     *     {@link StaffPosition#MAX}
     */
    public int clamp(int delta) {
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
     *     {@link StaffPosition#value()} counts; already limited by {@link #clamp}
     */
    public void moveBy(int delta) {
        for (var start : starts) {
            start.note().setStaffPosition(new StaffPosition(start.position().value() + delta));
        }
    }

    /**
     * The distinct lines of the notes, in note order.
     */
    public List<Line> lines() {
        var lines = new LinkedHashSet<Line>();

        for (var start : starts) {
            lines.add(start.line());
        }

        return List.copyOf(lines);
    }

    /**
     * A note on another staff position than its starting one adopts the accidental the song
     * decides there.
     */
    public void commit() {
        song.withModification(Strings.get(Strings.ACTION_EDIT_OP_MOVE_NOTE), () -> {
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
                var moved = !landedPosition.equals(start.position());

                line.modifyElement(line.getElementIndex(note), PITCH_AND_ACCIDENTAL, () -> {
                    note.setStaffPosition(landedPosition);

                    if (moved) {
                        note.adopt();
                    }
                });
            }
        });
    }
}
