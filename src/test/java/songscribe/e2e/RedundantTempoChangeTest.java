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
import org.junit.jupiter.api.Test;

import songscribe.Strings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OK on a tempo change that restates the song's tempo is refused with an alert that gives the
 * reason, keeps the dialog open and leaves the song unchanged.
 */
class RedundantTempoChangeTest extends AttachmentDialogE2ETest {

    @Test
    void testOkOnATempoChangeThatRestatesTheSongsTempoKeepsTheDialogOpenAndTheSongUnchanged() {
        buildThreeNotes();
        var undoLabelBefore = undoLabel();

        var dialog = openDialog(TEMPO_CHANGE, BARE_NOTE);
        var addButton = button(dialog, Strings.get(Strings.LABEL_BUTTON_ADD)).target();

        var alert = awaitAlert(addButton::doClick);

        assertThat(String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage())))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_TEMPO_CHANGE_REDUNDANT));
        alert.okButton().click();
        robot.waitForIdle();

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(valueAt(TEMPO_CHANGE, BARE_NOTE)).as("nothing is written").isNull();
        assertThat(undoLabel()).as("the edit adds no undo step").isEqualTo(undoLabelBefore);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }
}
