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

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.note;

/**
 * How the report of an edit travels through undo and redo: the undo of an edit that reported
 * changes delivers an empty report, because the undo reverses those changes along with the rest,
 * and the redo delivers an empty report too, because nothing in a replay records.
 */
class UndoControllerTest extends UnitTest {

    private static final int TIED = 3;
    private static final int OTHER = 4;
    private static final int FIRST_LINE = 0;
    private static final int INSERTED_INDEX = 1;

    /** A line with a tie from its first note to its second, and a note after them. */
    private static final String TIED_PAIR = TIED + " ~ " + TIED + " " + OTHER;

    @Test
    void testUndoAndRedoEachDeliverAnEmptyReport() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);

        try (var undo = new SongUndo(song)) {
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
}
