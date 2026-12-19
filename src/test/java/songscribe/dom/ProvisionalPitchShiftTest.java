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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;

/**
 * What {@link ProvisionalPitchShift} promises across its calls: a move shows on the notes and
 * records nothing, and a commit is one undo step that restores every note of every line.
 */
class ProvisionalPitchShiftTest extends UnitTest {

    private static final int FLAT_NOTE = 3;
    private static final int PLAIN_NOTE = 4;
    private static final int OTHER_LINE_NOTE = 6;
    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int FIRST_ELEMENT = 0;
    private static final int SECOND_ELEMENT = 1;
    private static final int ONE_STEP_DOWN = -1;
    private static final int ONE_STEP_UP = 1;
    private static final int BEYOND_THE_STAFF = 1000;

    private static NoteElement noteAt(Song song, int lineIndex, int index) {
        return (NoteElement) song.getLine(lineIndex).getElement(index);
    }

    @Test
    void testClampLimitsTheShiftSoThatEveryNoteStaysOnTheStaff() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + " " + PLAIN_NOTE);
        var shift = ProvisionalPitchShift.of(List.of(noteAt(song, FIRST_LINE, FIRST_ELEMENT),
            noteAt(song, FIRST_LINE, SECOND_ELEMENT)));

        assertThat(shift.clamp(ONE_STEP_UP)).isEqualTo(ONE_STEP_UP);
        assertThat(shift.clamp(BEYOND_THE_STAFF)).isEqualTo(StaffPosition.MAX.value() - PLAIN_NOTE);
        assertThat(shift.clamp(-BEYOND_THE_STAFF)).isEqualTo(StaffPosition.MIN.value() - FLAT_NOTE);
    }

    @Test
    void testMovingShowsTheNewPositionsAndRecordsNothingAndLeavesTheAccidentals() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var flat = noteAt(song, FIRST_LINE, FIRST_ELEMENT);
        var stateBefore = flat.accidentalState();
        var shift = ProvisionalPitchShift.of(List.of(flat));
        var recorder = new BatchRecorder(song);

        try {
            shift.moveBy(ONE_STEP_UP);

            assertThat(flat.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE + ONE_STEP_UP));
            assertThat(flat.accidentalState()).isEqualTo(stateBefore);
            assertThat(recorder.mutationLists()).isEmpty();
        } finally {
            recorder.dispose();
        }
    }

    @Test
    void testACommitIsOneUndoStepAcrossEveryLineAndItsUndoPutsEveryNoteBack() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE, String.valueOf(OTHER_LINE_NOTE));
        var first = noteAt(song, FIRST_LINE, FIRST_ELEMENT);
        var second = noteAt(song, FIRST_LINE, SECOND_ELEMENT);
        var other = noteAt(song, SECOND_LINE, FIRST_ELEMENT);
        var shift = ProvisionalPitchShift.of(List.of(first, second, other));
        var recorder = new BatchRecorder(song);

        try {
            shift.moveBy(ONE_STEP_DOWN);
            shift.commit();

            assertThat(recorder.edits()).as("one edit for all three lines").hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(first.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE));
            assertThat(second.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE));
            assertThat(other.getStaffPosition()).isEqualTo(new StaffPosition(OTHER_LINE_NOTE));

            recorder.edits().getFirst().redo();

            assertThat(first.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE + ONE_STEP_DOWN));
            assertThat(second.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE + ONE_STEP_DOWN));
            assertThat(other.getStaffPosition()).isEqualTo(new StaffPosition(OTHER_LINE_NOTE + ONE_STEP_DOWN));
        } finally {
            recorder.dispose();
        }
    }

    @Test
    void testLinesAreTheDistinctLinesOfTheNotes() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + " " + PLAIN_NOTE, String.valueOf(OTHER_LINE_NOTE));
        var shift = ProvisionalPitchShift.of(List.of(noteAt(song, FIRST_LINE, FIRST_ELEMENT),
            noteAt(song, FIRST_LINE, SECOND_ELEMENT), noteAt(song, SECOND_LINE, FIRST_ELEMENT)));

        assertThat(shift.lines()).containsExactlyInAnyOrder(song.getLine(FIRST_LINE), song.getLine(SECOND_LINE));
    }

    @Test
    void testACommitGivesANoteMovedOntoAFlattedPositionTheFlatInForceThere() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var plain = noteAt(song, FIRST_LINE, SECOND_ELEMENT);
        var shift = ProvisionalPitchShift.of(List.of(plain));

        shift.moveBy(FLAT_NOTE - PLAIN_NOTE);
        shift.commit();

        assertThat(plain.chainedAccidental().sounding()).isEqualTo(Accidental.FLAT);
    }

    @Test
    void testACommitAtDistanceZeroRecordsNothing() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var flat = noteAt(song, FIRST_LINE, FIRST_ELEMENT);
        var shift = ProvisionalPitchShift.of(List.of(flat));
        var revisionBefore = song.getRevision();

        shift.moveBy(ONE_STEP_UP);
        shift.moveBy(0);
        shift.commit();

        assertThat(song.getRevision()).isEqualTo(revisionBefore);
        assertThat(flat.accidentalState().intent()).isEqualTo(new AccidentalState.Chosen(Accidental.FLAT));
    }
}
