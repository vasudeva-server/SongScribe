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

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import songscribe.FileExtensions;
import songscribe.Strings;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The native save panel shows the name that a song without a file suggests. The rules of the name
 * are unit-tested.
 */
class SuggestedFileNameTest extends E2ETest {

    /** The slash and the colon divide a path, so the panel shows only a part of a name with one. */
    private static final String TITLE = "One/Two: Three";

    private static final String NUMBER = "7";

    private static final String SUGGESTED_NAME = "007 One Two Three";

    private final DialogDriver dialogs = new DialogDriver(app);

    @Test
    void testSaveAsOfANewSongSuggestsItsNumberAndTitle() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.enterText(dialog, SongSettingsDialog.TITLE_FIELD, TITLE);
        dialogs.enterText(dialog, SongSettingsDialog.NUMBER_FIELD, NUMBER);
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        // The panel holds the event thread until it closes.
        SwingUtilities.invokeLater(app.menuItemClick(
            SaveAsAction.class.getSimpleName(), item -> item.getAction() instanceof SaveAsAction));

        // The Finder's setting for file extensions decides whether the panel shows this one.
        assertThat(app.cancelSavePanel()).isIn(SUGGESTED_NAME, SUGGESTED_NAME + '.' + FileExtensions.MUSICXML);
    }
}
