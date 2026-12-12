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

import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Tempo;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A double-click on the song's tempo mark opens the tempo dialog on the song's own tempo, which
 * it changes as one undo step.
 */
class SongTempoDialogTest extends AttachmentDialogE2ETest {

    @Test
    void testADoubleClickOnTheMarkEditsTheSongsTempoAsOneUndoStep() {
        buildThreeNotes();
        var before = songTempo();

        var dialog = openSongTempo();
        assertThat(dialog.target().getTitle()).as("the dialog names the song's tempo")
            .isEqualTo(Strings.get(Strings.DIALOG_TEMPO_TITLE));
        dialog.spinner(TempoDialog.TEMPO_SPINNER).requireValue(before.beatsPerMinute().value());
        dialog.spinner(TempoDialog.TEMPO_SPINNER).increment();
        pressButton(dialog, modifyLabel());

        assertThat(songTempo().beatsPerMinute().value()).as("OK writes the song's tempo")
            .isEqualTo(before.beatsPerMinute().value() + 1);

        clickAction(Actions.UNDO_ACTION);

        assertThat(songTempo()).as("one Undo restores it").isEqualTo(before);
    }

    private Tempo songTempo() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getTempo()));
    }
}
