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

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import javax.swing.UIManager;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.ui.action.RevertToSavedAction;
import songscribe.ui.action.SaveAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The unsaved-changes mark in the window title and the state of Revert to Saved through a save, an
 * Undo past it, a Redo back to it and a revert. Which positions in the undo history are clean is
 * unit-tested in {@code UndoControllerTest}.
 */
class SavedPositionTest extends E2ETest {

    private static final String SAVED_PLACE = "New York";

    private static final String UNSAVED_PLACE = "Chittagong";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app, score);

    @AfterEach
    void forgetTheSavedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testTheTitleMarkAndRevertToSavedFollowTheSavedPositionThroughUndoAndRedo(@TempDir Path directory) {
        score.newSong();
        var file = directory.resolve("saved.musicxml").toFile();
        var cleanTitle = nameTheFile(file);
        requireClean(cleanTitle, "the new song");

        commitPlace(SAVED_PLACE);
        requireModified(cleanTitle, "an edit");

        save(file);
        requireClean(cleanTitle, "Save");

        undo.undo();
        requireModified(cleanTitle, "an Undo past the save");

        undo.redo();
        requireClean(cleanTitle, "a Redo back to the save");
    }

    @Test
    void testRevertToSavedAfterASaveAndALaterEditBringsBackTheSavedSong(@TempDir Path directory) {
        score.newSong();
        var file = directory.resolve("saved.musicxml").toFile();
        var cleanTitle = nameTheFile(file);

        commitPlace(SAVED_PLACE);
        save(file);

        commitPlace(UNSAVED_PLACE);
        requireModified(cleanTitle, "an edit after the save");

        var revert = dialogs.awaitAlert(() -> Objects.requireNonNull(
            AppDriver.findMenuItem(null, item -> item.getAction() instanceof RevertToSavedAction)).doClick());
        revert.requireTitle(Strings.get(Strings.CONFIRM_TITLE_REVERT_TO_SAVED));
        dialogs.pressButton(revert, Objects.requireNonNull(UIManager.getString("OptionPane.yesButtonText")));

        assertThat(place()).as("Revert to Saved brings back what the file holds").isEqualTo(SAVED_PLACE);
        requireClean(cleanTitle, "Revert to Saved");
        assertThat(UndoDriver.canUndo()).as("Revert to Saved leaves no undo step").isFalse();
    }

    /** Makes {@code file} the window's current file, and answers the title of the clean document. */
    private static String nameTheFile(File file) {
        GuiActionRunner.execute(() -> MainFrame.getInstance().setCurrentFile(file));

        return UndoDriver.title();
    }

    private void save(File file) {
        app.clickMenuItem("File > Save", item -> item.getAction() instanceof SaveAction);
        assertThat(file).as("Save writes the file").isNotEmpty();
    }

    private void commitPlace(String place) {
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialog.textBox(SongSettingsDialog.PLACE_FIELD).setText(place);
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
        assertThat(place()).as("OK commits the place").isEqualTo(place);
    }

    private String place() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> score.song().getMetadata().attribution().place()));
    }

    private static void requireClean(String cleanTitle, String after) {
        assertThat(UndoDriver.title()).as(after + ": no unsaved-changes mark").isEqualTo(cleanTitle);
        assertThat(canRevert()).as(after + ": Revert to Saved is disabled").isFalse();
    }

    private static void requireModified(String cleanTitle, String after) {
        assertThat(UndoDriver.title()).as(after + ": the unsaved-changes mark shows").isNotEqualTo(cleanTitle);
        assertThat(canRevert()).as(after + ": Revert to Saved is enabled").isTrue();
    }

    private static boolean canRevert() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> Objects.requireNonNull(
            AppDriver.findMenuItem(null, item -> item.getAction() instanceof RevertToSavedAction)).isEnabled()));
    }
}
