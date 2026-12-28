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
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.songOfElements;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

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
    private static final int ONE_STEP_UP = Direction.UP.ySign();
    private static final int ONE_STEP_DOWN = Direction.DOWN.ySign();
    private static final int BEYOND_THE_STAFF = 1000;
    private static final int FAST_BPM = 192;

    @Test
    void testAMoveStopsWhereTheFirstNoteOfTheGroupReachesTheLimitOfTheStaff() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + " " + PLAIN_NOTE);
        var higher = SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT));
        var lower = SongFactory.noteAt(song, new Cursor(FIRST_LINE, SECOND_ELEMENT));
        var interval = PLAIN_NOTE - FLAT_NOTE;
        var shift = ProvisionalPitchShift.of(List.of(higher, lower));

        assertThat(shift.moveBy(BEYOND_THE_STAFF)).isTrue();
        assertThat(lower.getStaffPosition()).isEqualTo(StaffPosition.MAX);
        assertThat(higher.getStaffPosition()).isEqualTo(new StaffPosition(StaffPosition.MAX.value() - interval));
        assertThat(shift.moveBy(BEYOND_THE_STAFF)).as("already at the limit").isFalse();

        assertThat(shift.moveBy(-BEYOND_THE_STAFF)).isTrue();
        assertThat(higher.getStaffPosition()).isEqualTo(StaffPosition.MIN);
        assertThat(lower.getStaffPosition()).isEqualTo(new StaffPosition(StaffPosition.MIN.value() + interval));
    }

    @Test
    void testMovingShowsTheNewPositionsAndRecordsNothingAndLeavesTheAccidentals() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var flat = SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT));
        var stateBefore = flat.accidentalState();
        var shift = ProvisionalPitchShift.of(List.of(flat));
        BatchRecorder.whileRecording(song, recorder -> {
            shift.moveBy(ONE_STEP_DOWN);

            assertThat(flat.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE + ONE_STEP_DOWN));
            assertThat(flat.accidentalState()).isEqualTo(stateBefore);
            assertThat(recorder.mutationLists()).isEmpty();
        });
    }

    @Test
    void testACommitIsOneUndoStepAcrossEveryLineAndItsUndoPutsEveryNoteBack() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE, String.valueOf(OTHER_LINE_NOTE));
        var first = SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT));
        var second = SongFactory.noteAt(song, new Cursor(FIRST_LINE, SECOND_ELEMENT));
        var other = SongFactory.noteAt(song, new Cursor(SECOND_LINE, FIRST_ELEMENT));
        var shift = ProvisionalPitchShift.of(List.of(first, second, other));
        BatchRecorder.whileRecording(song, recorder -> {
            shift.moveBy(ONE_STEP_UP);
            shift.commit();

            assertThat(recorder.edits()).as("one edit for all three lines").hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(first.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE));
            assertThat(second.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE));
            assertThat(other.getStaffPosition()).isEqualTo(new StaffPosition(OTHER_LINE_NOTE));

            recorder.edits().getFirst().redo();

            assertThat(first.getStaffPosition()).isEqualTo(new StaffPosition(FLAT_NOTE + ONE_STEP_UP));
            assertThat(second.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE + ONE_STEP_UP));
            assertThat(other.getStaffPosition()).isEqualTo(new StaffPosition(OTHER_LINE_NOTE + ONE_STEP_UP));
        });
    }

    @Test
    void testARefusedMoveAnswersRefusedAndPutsEveryNoteBackAndLeavesNoUndoStep() {
        var grace = graceQuaver();
        grace.setSlide(Slide.GLISSANDO);

        // Once the grace note is gone, its host stands first and loses its tempo change, and the beat
        // change then leaves the range.
        var song = songOfElements(
            tempo(BeatUnit.CROTCHET, BeatsPerMinute.MIN),
            List.of(List.of(
                grace,
                marked(crotchet(), tempoChange(BeatUnit.CROTCHET, FAST_BPM)),
                crotchet(),
                marked(crotchet(), beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER)))));
        assertThat(TempoMap.from(song).firstOutOfRange()).as("the fixture starts in range").isNull();

        var before = SongReading.from(song);
        var shift = ProvisionalPitchShift.of(List.of(grace));
        BatchRecorder.whileRecording(song, recorder -> {
            shift.moveBy(ONE_STEP_UP);

            assertThat(shift.commit()).isEqualTo(EditOutcome.REFUSED);
            assertThat(SongReading.from(song)).isEqualTo(before);
            assertThat(recorder.edits()).isEmpty();
        });
    }

    @Test
    void testAShiftOfOneEndOfATieAcrossTwoLinesMovesBothNotesAndOneUndoPutsBothBack() {
        var song = compactSong(Key.NO_ACCIDENTALS, PLAIN_NOTE + " ~", String.valueOf(PLAIN_NOTE));
        var anchor = SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT));
        var end = SongFactory.noteAt(song, new Cursor(SECOND_LINE, FIRST_ELEMENT));

        assertThat(anchor.isTiedTo(end)).as("the fixture reaches the case only if the notes are tied").isTrue();

        var shift = ProvisionalPitchShift.of(List.of(anchor));
        BatchRecorder.whileRecording(song, recorder -> {
            shift.moveBy(ONE_STEP_UP);
            shift.commit();

            assertThat(anchor.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE + ONE_STEP_UP));
            assertThat(end.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE + ONE_STEP_UP));
            assertThat(recorder.edits()).as("one edit for both lines").hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(anchor.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE));
            assertThat(end.getStaffPosition()).isEqualTo(new StaffPosition(PLAIN_NOTE));
        });
    }

    @Test
    void testLinesAreTheDistinctLinesOfTheNotes() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + " " + PLAIN_NOTE, String.valueOf(OTHER_LINE_NOTE));
        var shift = ProvisionalPitchShift.of(List.of(SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT)),
            SongFactory.noteAt(song, new Cursor(FIRST_LINE, SECOND_ELEMENT)), SongFactory.noteAt(song, new Cursor(SECOND_LINE, FIRST_ELEMENT))));

        assertThat(shift.lines()).containsExactlyInAnyOrder(song.getLine(FIRST_LINE), song.getLine(SECOND_LINE));
    }

    @Test
    void testACommitGivesANoteMovedOntoAFlattedPositionTheFlatInForceThere() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var plain = SongFactory.noteAt(song, new Cursor(FIRST_LINE, SECOND_ELEMENT));
        var shift = ProvisionalPitchShift.of(List.of(plain));

        shift.moveBy(FLAT_NOTE - PLAIN_NOTE);
        shift.commit();

        assertThat(plain.chainedAccidental().sounding()).isEqualTo(Accidental.FLAT);
    }

    @Test
    void testACommitAtDistanceZeroRecordsNothing() {
        var song = compactSong(Key.NO_ACCIDENTALS, FLAT_NOTE + "f " + PLAIN_NOTE);
        var flat = SongFactory.noteAt(song, new Cursor(FIRST_LINE, FIRST_ELEMENT));
        var shift = ProvisionalPitchShift.of(List.of(flat));
        var revisionBefore = song.getRevision();

        shift.moveBy(ONE_STEP_DOWN);
        shift.moveBy(0);
        shift.commit();

        assertThat(song.getRevision()).isEqualTo(revisionBefore);
        assertThat(flat.accidentalState().intent()).isEqualTo(new AccidentalState.Chosen(Accidental.FLAT));
    }
}
