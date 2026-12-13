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

package songscribe.e2e;

import org.junit.jupiter.api.Test;

import songscribe.Strings;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.BARE_NOTE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * OK on a tempo change that restates the song's tempo is refused with an alert that gives the
 * reason, keeps the dialog open and leaves the song unchanged.
 */
class RedundantTempoChangeTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    @Test
    void testOkOnATempoChangeThatRestatesTheSongsTempoKeepsTheDialogOpenAndTheSongUnchanged() {
        score.loadFixture(ScoreDriver.THREE_NOTES);
        var cleanTitle = UndoDriver.title();

        var dialog = attachments.openDialog(TEMPO_CHANGE, BARE_NOTE);
        var addButton = dialogs.button(dialog, Strings.get(Strings.LABEL_BUTTON_ADD)).target();

        var alert = dialogs.awaitAlert(addButton::doClick);

        assertThat(dialogs.messageOf(alert))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_TEMPO_CHANGE_REDUNDANT));
        alert.okButton().click();
        app.robot().waitForIdle();

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(attachments.valueAt(TEMPO_CHANGE, BARE_NOTE)).as("nothing is written").isNull();
        UndoDriver.assertUnmodified(cleanTitle, "the refused OK");

        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }
}
