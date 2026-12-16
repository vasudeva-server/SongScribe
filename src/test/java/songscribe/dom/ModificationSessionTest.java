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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.TieRemoval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.LineEdits.move;
import static songscribe.dom.SongFactory.compactSong;

/**
 * The gate {@link ModificationSession} puts on every modification rule: what a rule changes joins
 * the edit's batch, so one undo restores both and one redo repeats both; no rule runs while an edit
 * is undone or redone; and none judges an edit that throws, whose batch is still delivered.
 *
 * <p>The tie rule is the probe: moving one note of a tied pair to another pitch is an edit it
 * removes the tie for.
 */
class ModificationSessionTest extends UnitTest {

    /** The staff position every tied note starts at. */
    private static final int TIED = 3;

    /** Another staff position, at a different pitch. */
    private static final int OTHER = 4;

    private static final int ANCHOR = 0;
    private static final int END = 1;
    private static final int FIRST_LINE = 0;

    /** A line with a tie from its first note to its second, and a note after them. */
    private static final String TIED_PAIR = TIED + " ~ " + TIED + " " + OTHER;

    @Test
    void testOneUndoRestoresTheEditAndWhatARuleRemovedForItAndOneRedoRepeatsBoth() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) line.getElement(ANCHOR);
        var end = (NoteElement) line.getElement(END);
        var recorder = new BatchRecorder();

        try {
            song.withModification(() -> move(line, END, OTHER));

            assertThat(anchor.isTiedToNext()).as("the fixture reaches the case only if the edit removes the tie").isFalse();

            var edit = recorder.edits().getFirst();
            edit.undo();

            assertThat(end.getStaffPosition().value()).isEqualTo(TIED);
            assertThat(anchor.isTiedTo(end)).isTrue();

            edit.redo();

            assertThat(end.getStaffPosition().value()).isEqualTo(OTHER);
            assertThat(anchor.isTiedToNext()).isFalse();
        } finally {
            recorder.dispose();
        }
    }

    /**
     * The edit brings the tied notes back to one pitch, so its undo leaves a tie that the rule
     * would remove.
     */
    @Test
    void testAnUndoRunsNoRule() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) line.getElement(ANCHOR);
        var end = (NoteElement) line.getElement(END);
        song.withoutMutationTracking(() -> move(line, END, OTHER));

        var recorder = new BatchRecorder();

        try {
            song.withModification(() -> move(line, END, TIED));

            assertThat(anchor.isTiedToNext()).as("the fixture reaches the case only if the edit keeps the tie").isTrue();

            recorder.edits().getFirst().undo();

            assertThat(end.getStaffPosition().value()).isEqualTo(OTHER);
            assertThat(anchor.isTiedToNext())
                .as("the undo leaves a tie across two pitches, and nothing removes it")
                .isTrue();
        } finally {
            recorder.dispose();
        }
    }

    /**
     * What the edit moved the note from and to, and which of them an undo or a redo delivers
     * before and after.
     */
    private enum Direction {
        UNDO(OTHER, TIED),
        REDO(TIED, OTHER);

        private final int staffPositionBefore;
        private final int staffPositionAfter;

        Direction(int staffPositionBefore, int staffPositionAfter) {
            this.staffPositionBefore = staffPositionBefore;
            this.staffPositionAfter = staffPositionAfter;
        }

        void run(DeliveredEdit edit) {
            switch (this) {
                case UNDO -> edit.undo();
                case REDO -> {
                    edit.undo();
                    edit.redo();
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testAnUndoAndARedoEachDeliverTheChangesTheyMake(Direction direction) {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED + " " + OTHER);
        var line = song.getLine(FIRST_LINE);
        var recorder = new BatchRecorder();

        try {
            song.withModification(() -> move(line, ANCHOR, OTHER));
            direction.run(recorder.edits().getFirst());

            assertThat(recorder.batches().getLast()).singleElement().isInstanceOfSatisfying(
                ElementModification.class,
                change -> {
                    assertThat(staffPositionOf(change.beforeElement())).as("before the replay")
                        .isEqualTo(direction.staffPositionBefore);
                    assertThat(staffPositionOf(change.afterElement())).as("after the replay")
                        .isEqualTo(direction.staffPositionAfter);
                });
        } finally {
            recorder.dispose();
        }
    }

    private static int staffPositionOf(StaffElement note) {
        return ((NoteElement) note).getStaffPosition().value();
    }

    /**
     * The edit throws after it moves the end of the tie, so no rule judges it, and its redo leaves
     * a tie that the rule would remove.
     */
    @Test
    void testARedoRunsNoRule() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) line.getElement(ANCHOR);
        var end = (NoteElement) line.getElement(END);
        var recorder = new BatchRecorder();

        try {
            assertThatThrownBy(() -> moveTheEndAndThrow(song)).isInstanceOf(IllegalStateException.class);

            var edit = recorder.edits().getFirst();
            edit.undo();

            edit.redo();

            assertThat(end.getStaffPosition().value()).isEqualTo(OTHER);
            assertThat(anchor.isTiedToNext())
                .as("the redo leaves a tie across two pitches, and nothing removes it")
                .isTrue();
        } finally {
            recorder.dispose();
        }
    }

    private static void moveTheEndAndThrow(Song song) {
        song.withModification(() -> {
            move(song.getLine(FIRST_LINE), END, OTHER);
            throw new IllegalStateException("the edit stops part way");
        });
    }

    @Test
    void testAnEditThatThrowsRunsNoRuleAndItsBatchIsStillDelivered() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) line.getElement(ANCHOR);
        var recorder = new BatchRecorder();

        try {
            assertThatThrownBy(() -> moveTheEndAndThrow(song)).isInstanceOf(IllegalStateException.class);

            assertThat(anchor.isTiedToNext()).isTrue();
            assertThat(recorder.batches()).singleElement()
                .satisfies(batch -> assertThat(batch).noneMatch(TieRemoval.class::isInstance));
        } finally {
            recorder.dispose();
        }
    }
}
