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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.Song;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.note;

/**
 * How the report of an edit travels through undo and redo: the undo of an edit that reported
 * changes delivers an empty report, because the undo reverses those changes along with the rest,
 * and the redo delivers an empty report too, because nothing in a replay records. And whether the
 * document is modified once the history has dropped a step.
 */
class UndoControllerTest extends UnitTest {

    private static final int TIED = 3;
    private static final int OTHER = 4;
    private static final int FIRST_LINE = 0;
    private static final int INSERTED_INDEX = 1;

    /** More edits than the history retains. */
    private static final int EDITS_PAST_THE_HISTORY = 200;

    /** A line with a tie from its first note to its second, and a note after them. */
    private static final String TIED_PAIR = TIED + " ~ " + TIED + " " + OTHER;

    @Test
    void testUndoAndRedoEachDeliverAnEmptyReport() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);

        try (var undo = new SongUndo()) {
            var changes = undo.changes();
            song.withModification(() -> line.insertRun(INSERTED_INDEX, List.of(note(OTHER))));

            assertThat(changes.getFirst().getReport().isEmpty()).as("the edit breaks the tie and reports it").isFalse();

            undo.undo();

            assertThat(changes).as("the undo delivers one report").hasSize(2);
            assertThat(changes.get(1).getReport().isEmpty()).as("the undo's report").isTrue();

            undo.redo();

            assertThat(changes).as("the redo delivers one report").hasSize(3);
            assertThat(changes.get(2).getReport().isEmpty()).as("the redo's report").isTrue();
        }
    }

    @Test
    void testADocumentStaysModifiedWhenTheHistoryDroppedItsFirstEdit() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);

        try (var undo = new SongUndo()) {
            makeEdits(song, EDITS_PAST_THE_HISTORY);
            undoEverything(undo);

            assertThat(song.getRowHeightAdjustmentSs()).as("the first edit is past undoing").isNotZero();
            assertThat(undo.isModified()).isTrue();
        }
    }

    @Test
    void testADocumentReturnsToCleanWhenTheHistoryDroppedOnlyTheEditsBeforeItsSave() {
        var retainedEdits = retainedEdits();
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);

        try (var undo = new SongUndo()) {
            makeEdits(song, 1);
            undo.markSaved();
            var savedAdjustment = song.getRowHeightAdjustmentSs();

            makeEdits(song, retainedEdits);
            assertThat(undo.isModified()).as("modified by the edits after the save").isTrue();

            undoEverything(undo);

            assertThat(song.getRowHeightAdjustmentSs())
                .as("the edit before the save is past undoing")
                .isEqualTo(savedAdjustment);
            assertThat(undo.isModified()).isFalse();
        }
    }

    /** How many of the latest edits the history can undo. */
    private static int retainedEdits() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);

        try (var undo = new SongUndo()) {
            makeEdits(song, EDITS_PAST_THE_HISTORY);
            undoEverything(undo);
        }

        return EDITS_PAST_THE_HISTORY - (int) song.getRowHeightAdjustmentSs();
    }

    /** Makes {@code count} edits, each of which adds one to the row height adjustment. */
    private static void makeEdits(Song song, int count) {
        for (var edit = 0; edit < count; edit++) {
            song.withModification(() -> song.setRowHeightAdjustmentSs(song.getRowHeightAdjustmentSs() + 1));
        }
    }

    private static void undoEverything(SongUndo undo) {
        for (var step = 0; step < EDITS_PAST_THE_HISTORY; step++) {
            undo.undo();
        }
    }
}
