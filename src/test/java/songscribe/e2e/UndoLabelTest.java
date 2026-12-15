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
package songscribe.e2e;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The text of the Undo command after a command edits the song, and after a new song replaces the
 * edited one. How each step is named is unit-tested in {@code UndoHistoryTest}.
 */
class UndoLabelTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testUndoNamesTheCommandThatEditedTheSongAndNamesNothingInTheNextSong() {
        score.newSong();

        var addLine = Strings.get(Strings.MENU_SONG_LINE_AT_END);
        app.clickMenuItem(addLine, item -> addLine.equals(item.getText()));

        assertThat(undoCommandText()).as("after the command")
            .isEqualTo(UndoDriver.undoLabelOf(Strings.ACTION_EDIT_OP_INSERT_LINE));

        score.newSong();

        assertThat(undoCommandText()).as("in the next song").isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO));
        assertThat(undo.canUndo()).as("the next song has an undo step").isFalse();
    }

    /** @return null when the call on the event thread answers nothing, which fails the assertion */
    private static @Nullable String undoCommandText() {
        return GuiActionRunner.execute(Actions.UNDO_ACTION::getName);
    }
}
