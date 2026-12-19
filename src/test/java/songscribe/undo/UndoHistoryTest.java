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

package songscribe.undo;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReport;
import songscribe.dom.Key;
import songscribe.dom.OpName;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.dom.Ss;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;

/**
 * How each step of the history is named, and whether the song is modified
 * after its load and once the history has dropped a step.
 */
class UndoHistoryTest extends UnitTest {

    /** More edits than the history retains. */
    private static final int EDITS_PAST_THE_HISTORY = 200;

    private static final String ONE_NOTE = "0";

    private static final OpName LABEL = OpName.of(Strings.ACTION_EDIT_OP_PASTE);
    private static final OpName PENDING_NAME = OpName.of(Strings.ACTION_EDIT_OP_CUT);

    @Test
    void testADocumentStaysModifiedWhenTheHistoryDroppedItsFirstEdit() {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            makeEdits(song, EDITS_PAST_THE_HISTORY);
            undoEverything(undo);

            assertThat(song.getRowHeightAdjustmentSs().value()).as("the first edit is past undoing").isNotZero();
            assertThat(undo.history().isModified()).isTrue();
        }
    }

    @Test
    void testADocumentReturnsToCleanWhenTheHistoryDroppedOnlyTheEditsBeforeItsSave() {
        var retainedEdits = retainedEdits();
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            makeEdits(song, 1);
            undo.history().markSaved();
            var savedAdjustment = song.getRowHeightAdjustmentSs();

            makeEdits(song, retainedEdits);
            assertThat(undo.history().isModified()).as("modified by the edits after the save").isTrue();

            undoEverything(undo);

            assertThat(song.getRowHeightAdjustmentSs())
                .as("the edit before the save is past undoing")
                .isEqualTo(savedAdjustment);
            assertThat(undo.history().isModified()).isFalse();
        }
    }

    @Test
    void testASongThatItsLoadChangedIsModifiedUntilItIsSaved() {
        var loadReport = new ChangeReport(
            List.of(new ReportedChange(ChangeHeading.BEAMS_REMOVED, ChangeReason.General.BEAM_TIED_NOTES, null)));

        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song, loadReport)) {
            assertThat(undo.history().isModified()).as("modified after the load").isTrue();

            undo.history().markSaved();

            assertThat(undo.history().isModified()).as("modified after the save").isFalse();
        }
    }

    /**
     * @param label        the label of the edit itself, or null for none
     * @param pendingName  the name given around the edit, or null for none
     * @param expectedName the name of the step
     */
    private record NameCase(String description, @Nullable OpName label, @Nullable OpName pendingName, OpName expectedName) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NameCase> nameCases() {
        var nameOfTheChange = OpName.of(Strings.ACTION_EDIT_OP_CHANGE_LAYOUT);

        return Stream.of(
            new NameCase("a label and a pending name", LABEL, PENDING_NAME, LABEL),
            new NameCase("a label alone", LABEL, null, LABEL),
            new NameCase("a pending name alone", null, PENDING_NAME, PENDING_NAME),
            new NameCase("neither", null, null, nameOfTheChange));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nameCases")
    void testAStepIsNamedByItsLabelElseByThePendingNameElseByItsChange(NameCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            var history = undo.history();

            history.withPendingOpName(
                testCase.pendingName(),
                () -> song.edit(testCase.label(), () -> song.setRowHeightAdjustmentSs(new Ss(1))));

            assertThat(history.undoLabel())
                .isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, testCase.expectedName().text()));

            history.undo();

            assertThat(history.redoLabel())
                .isEqualTo(Strings.get(Strings.ACTION_EDIT_REDO_LABELED, testCase.expectedName().text()));
        }
    }

    @Test
    void testAnInnerBracketWithNoNameKeepsTheOuterName() {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            var history = undo.history();

            history.withPendingOpName(
                PENDING_NAME,
                () -> history.withPendingOpName(null, () -> song.edit(null, () -> song.setRowHeightAdjustmentSs(new Ss(1)))));

            assertThat(history.undoLabel())
                .isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, PENDING_NAME.text()));
        }
    }

    @Test
    void testTheUndoAndRedoCommandsNameNoStepWhenThereIsNone() {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            var history = undo.history();

            assertThat(history.undoLabel()).isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO));
            assertThat(history.redoLabel()).isEqualTo(Strings.get(Strings.ACTION_EDIT_REDO));
        }
    }

    /** How many of the latest edits the history can undo. */
    private static int retainedEdits() {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);

        try (var undo = new SongUndo(song)) {
            makeEdits(song, EDITS_PAST_THE_HISTORY);
            undoEverything(undo);
        }

        return EDITS_PAST_THE_HISTORY - (int) song.getRowHeightAdjustmentSs().value();
    }

    /** Makes {@code count} edits, each of which adds one to the row height adjustment. */
    private static void makeEdits(Song song, int count) {
        for (var edit = 0; edit < count; edit++) {
            song.withModification(() -> song.setRowHeightAdjustmentSs(new Ss(song.getRowHeightAdjustmentSs().value() + 1)));
        }
    }

    private static void undoEverything(SongUndo undo) {
        var history = undo.history();

        while (history.canUndo()) {
            history.undo();
        }
    }
}
