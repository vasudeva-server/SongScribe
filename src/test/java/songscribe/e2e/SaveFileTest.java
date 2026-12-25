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

import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.FileExtensions;
import songscribe.Strings;
import songscribe.ui.action.Actions;
import songscribe.ui.action.RevertToSavedAction;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Saving a song.
 * <p>
 * A real click inserts a note with no lyric, the linter reports it, and Save, Save As and the close
 * of the window then ask before they write. "Cancel" writes nothing, leaves the window's current file
 * as it was and keeps the Messages panel's rows; "Save" writes the file. The checks are unit-tested.
 * <p>
 * The unsaved-changes mark in the window title and the state of Revert to Saved follow a save, an
 * Undo past it, a Redo back to it and a revert; which positions in the undo history are clean is
 * unit-tested in {@code UndoHistoryTest}. The native save panel shows the name that a song without a
 * file suggests; the rules of the name are unit-tested.
 */
class SaveFileTest extends E2ETest {

    private static final String SAVED_PLACE = "New York";

    private static final String UNSAVED_PLACE = "Chittagong";

    private static final String REVERT_TO_SAVED = "File > Revert to Saved";

    /** The slash and the colon divide a path, so the panel shows only a part of a name with one. */
    private static final String TITLE = "One/Two: Three";

    private static final String NUMBER = "7";

    private static final String SUGGESTED_NAME = "007 One Two Three";

    private static final String UNTOUCHED_CONTENT = "the file Save must not write";

    /** What a written MusicXML file holds and {@link #UNTOUCHED_CONTENT} does not. */
    private static final String WRITTEN_FILE_MARKER = "score-partwise";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    @AfterEach
    void forgetTheCurrentFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testCancelOnSaveWritesNothingAndKeepsTheCurrentFileTheModifiedStateAndTheRows(@TempDir Path directory)
        throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        dialogs.pressAlertCancel(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(score.scoreView().getDocument().getFile()).as("the current file is unchanged")
            .isEqualTo(file.toFile());
        assertThat(undo.isModified()).as("the song is still unsaved").isTrue();
        assertThat(panel.rowCount()).as("Cancel on Save keeps the rows").isEqualTo(rows);
    }

    @Test
    void testSaveOnTheLintQuestionWritesTheFile(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);

        dialogs.pressSave(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is written").contains(WRITTEN_FILE_MARKER);
        assertThat(undo.isModified()).as("the song is saved").isFalse();
    }

    @Test
    void testCancelOnSaveAsWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        dialogs.pressAlertCancel(confirmationOf(SaveAsAction.class));

        assertThat(Files.readString(file)).as("Cancel on Save As writes nothing").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(panel.rowCount()).as("Cancel on Save As keeps the rows").isEqualTo(rows);
    }

    @Test
    void testCancelOnTheWindowCloseWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        // "Don't Save" here quits the process; "Save" leads to the lint confirmation, and its "Cancel"
        // cancels the quit.
        var frame = MainFrame.getInstance();
        var saveChanges = dialogs.awaitAlert(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressSave(saveChanges);
        var closeAlert = dialogs.awaitAlert();
        closeAlert.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));
        dialogs.pressAlertCancel(closeAlert);

        assertThat(Files.readString(file)).as("Cancel on the close writes nothing").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(panel.rowCount()).as("Cancel on the close keeps the rows").isEqualTo(rows);
    }

    /**
     * Makes {@code file}, holding {@link #UNTOUCHED_CONTENT}, the window's current file, then
     * inserts a note with no lyric, which the missing-lyric rule flags.
     */
    private Path openAFileWithANoteWithNoLyric(Path directory) throws IOException {
        var file = directory.resolve("blocked.musicxml");
        Files.writeString(file, UNTOUCHED_CONTENT);
        score.newSong(file.toFile());
        panel.showMessagesPanel();

        score.buildNotes(Actions.QUARTER_NOTE_ACTION, ScoreDriver.MIDDLE_STAFF_LINE);

        assertThat(GuiActionRunner.execute(() -> score.scoreView().getLintReport().isEmpty()))
            .as("the note the click inserted has no lyric, so the report is not empty")
            .isFalse();

        return file;
    }

    /** Clicks the File menu's item for {@code actionClass}, and gives the confirmation that it shows. */
    private JOptionPaneFixture confirmationOf(Class<? extends UIAction> actionClass) {
        var confirmation = dialogs.awaitAlertFromMenu(
            actionClass.getSimpleName(), item -> actionClass.isInstance(item.getAction()));
        confirmation.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));

        return confirmation;
    }

    @Test
    void testTheTitleMarkAndRevertToSavedFollowTheSavedPositionThroughUndoAndRedo(@TempDir Path directory) {
        var file = directory.resolve("saved.musicxml").toFile();
        score.newSong(file);
        var cleanTitle = undo.cleanTitle();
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
        var file = directory.resolve("saved.musicxml").toFile();
        score.newSong(file);
        var cleanTitle = undo.cleanTitle();

        commitPlace(SAVED_PLACE);
        save(file);

        commitPlace(UNSAVED_PLACE);
        requireModified(cleanTitle, "an edit after the save");

        var revert = dialogs.awaitAlertFromMenu(REVERT_TO_SAVED, SaveFileTest::isRevertToSaved);
        revert.requireTitle(Strings.get(Strings.CONFIRM_TITLE_REVERT_TO_SAVED));
        dialogs.pressRevert(revert);

        assertThat(place()).as("Revert to Saved brings back what the file holds").isEqualTo(SAVED_PLACE);
        requireClean(cleanTitle, "Revert to Saved");
        assertThat(undo.canUndo()).as("Revert to Saved leaves no undo step").isFalse();
    }

    private void save(File file) {
        app.clickMenuItem("File > Save", item -> item.getAction() instanceof SaveAction);
        assertThat(file).as("Save writes the file").isNotEmpty();
    }

    private void commitPlace(String place) {
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialog.textBox(SongSettingsDialog.PLACE_FIELD).setText(place);
        dialogs.pressOk(dialog);
        assertThat(place()).as("OK commits the place").isEqualTo(place);
    }

    private String place() {
        return AppDriver.readOnEventThread(() -> score.song().getMetadata().attribution().place());
    }

    private void requireClean(CleanTitle cleanTitle, String after) {
        undo.assertTitleClean(cleanTitle, after);
        assertThat(canRevert()).as(after + ": Revert to Saved is disabled").isFalse();
    }

    private void requireModified(CleanTitle cleanTitle, String after) {
        undo.assertTitleModified(cleanTitle, after);
        assertThat(canRevert()).as(after + ": Revert to Saved is enabled").isTrue();
    }

    private boolean canRevert() {
        return app.isMenuItemEnabled(REVERT_TO_SAVED, SaveFileTest::isRevertToSaved);
    }

    private static boolean isRevertToSaved(JMenuItem item) {
        return item.getAction() instanceof RevertToSavedAction;
    }

    @Test
    void testSaveAsOfANewSongSuggestsItsNumberAndTitle() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.enterText(dialog, SongSettingsDialog.TITLE_FIELD, TITLE);
        dialogs.enterText(dialog, SongSettingsDialog.NUMBER_FIELD, NUMBER);
        dialogs.pressOk(dialog);

        // The panel holds the event thread until it closes.
        SwingUtilities.invokeLater(app.menuItemClick(
            SaveAsAction.class.getSimpleName(), item -> item.getAction() instanceof SaveAsAction));

        // The Finder's setting for file extensions decides whether the panel shows this one.
        assertThat(app.cancelSavePanel()).isIn(SUGGESTED_NAME, SUGGESTED_NAME + '.' + FileExtensions.MUSICXML);
    }
}
