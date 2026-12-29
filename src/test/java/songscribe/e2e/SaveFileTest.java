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
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.io.SongFormat;
import songscribe.ui.action.NewAction;
import songscribe.ui.action.QuitAction;
import songscribe.ui.action.RevertToSavedAction;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Saving a song, and the questions that protect unsaved changes.
 * <p>
 * A real click inserts a note with no lyric, the linter reports it, and Save, Save As and the close
 * of the window then ask first. Cancel at Save and at the close of the window writes nothing. Cancel
 * at Save and at Save As keeps the current file and the modified state. Cancel at each of the three
 * keeps the rows of the Messages panel. "Save" at Save writes the file. Print warns that the song
 * cannot be printed. The lint checks are unit-tested.
 * <p>
 * Cancel and Escape at Revert to Saved keep the edit made after the save, the modified mark and the
 * undo step. Cancel at the question that File > New or File > Close Window asks about unsaved
 * changes keeps the song open and modified.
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
    private final UndoDriver undo = new UndoDriver(app);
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

        dialogs.pressCancel(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        requireUnsavedWithRows(file, rows);
    }

    @Test
    void testPrintOfASongWithErrorsWarnsThatItCannotBePrinted(@TempDir Path directory) throws IOException {
        openAFileWithANoteWithNoLyric(directory);

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().printAction);

        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_PRINT));
        assertThat(dialogs.messageOf(alert))
            .isEqualTo(Strings.get(Strings.ALERT_OUTPUT_WITH_ERRORS, Strings.get(Strings.ALERT_OUTPUT_PRINT)));
        dialogs.dismissAlert(alert);
    }

    @Test
    void testSaveOnTheLintQuestionWritesTheFile(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);

        dialogs.pressSave(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is written").contains(WRITTEN_FILE_MARKER);
        assertThat(undo.isModified()).as("the song is saved").isFalse();
    }

    @Test
    void testCancelOnSaveAsKeepsTheCurrentFileTheModifiedStateAndTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        dialogs.pressCancel(confirmationOf(SaveAsAction.class));

        requireUnsavedWithRows(file, rows);
    }

    private void requireUnsavedWithRows(Path file, int rows) {
        assertThat(AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getDocument().getFile()))
            .as("the current file is unchanged")
            .isEqualTo(file.toFile());
        assertThat(undo.isModified()).as("the song is still unsaved").isTrue();
        assertThat(panel.rowCount()).as("the Messages panel keeps its rows").isEqualTo(rows);
    }

    @Test
    void testCancelOnTheWindowCloseWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        // "Don't Save" here quits the process; "Save" leads to the lint confirmation, and its "Cancel"
        // cancels the quit.
        var frame = AppDriver.mainFrame();
        var saveChanges = dialogs.awaitAlert(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressSave(saveChanges);
        var closeAlert = dialogs.awaitAlert();
        closeAlert.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));
        dialogs.pressCancel(closeAlert);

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

        score.buildNotes(AppDriver.quarterNoteAction(), ScoreDriver.MIDDLE_STAFF_LINE);

        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getLintReport().isEmpty()))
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
        var cleanTitle = editAfterASave(directory);

        dialogs.pressRevert(revertConfirmation());

        assertThat(place()).as("Revert to Saved brings back what the file holds").isEqualTo(SAVED_PLACE);
        requireClean(cleanTitle, "Revert to Saved");
        assertThat(undo.canUndo()).as("Revert to Saved leaves no undo step").isFalse();
    }

    private record DismissalCase(String description, Consumer<JOptionPaneFixture> dismiss) {

        @Override
        public String toString() {
            return description;
        }
    }

    private Stream<DismissalCase> dismissalCases() {
        return Stream.of(
            new DismissalCase("Cancel", dialogs::pressCancel),
            new DismissalCase("Escape", dialogs::pressEscape));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dismissalCases")
    void testCancelOrEscapeOnRevertToSavedKeepsTheEditTheModifiedMarkAndTheUndoStep(
        DismissalCase testCase, @TempDir Path directory) {
        var cleanTitle = editAfterASave(directory);

        testCase.dismiss().accept(revertConfirmation());

        requireTheEditAfterTheSave(cleanTitle, testCase + " on Revert to Saved");
    }

    private record UnsavedChangesCase(String description, Class<? extends UIAction> actionClass) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<UnsavedChangesCase> unsavedChangesCases() {
        return Stream.of(
            new UnsavedChangesCase("File > New", NewAction.class),
            new UnsavedChangesCase("File > Close Window", QuitAction.class));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsavedChangesCases")
    void testCancelOnTheUnsavedChangesQuestionKeepsTheSongAndItsModifiedState(UnsavedChangesCase testCase) {
        score.newSong();
        commitPlace(UNSAVED_PLACE);
        var song = AppDriver.readOnEventThread(score::song);

        var saveChanges = dialogs.awaitAlertFromMenu(
            testCase.description(), item -> testCase.actionClass().isInstance(item.getAction()));
        saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressCancel(saveChanges);

        assertThat(AppDriver.readOnEventThread(score::song)).as("the same song is open").isSameAs(song);
        assertThat(undo.isModified()).as("the song is still unsaved").isTrue();
    }

    /**
     * Saves a song whose place is {@link #SAVED_PLACE}, then changes the place to
     * {@link #UNSAVED_PLACE}.
     *
     * @return the title of the window when the song is unmodified
     */
    private CleanTitle editAfterASave(Path directory) {
        var file = directory.resolve("saved.musicxml").toFile();
        score.newSong(file);
        var cleanTitle = undo.cleanTitle();

        commitPlace(SAVED_PLACE);
        save(file);

        commitPlace(UNSAVED_PLACE);
        requireModified(cleanTitle, "an edit after the save");

        return cleanTitle;
    }

    private JOptionPaneFixture revertConfirmation() {
        var confirmation = dialogs.awaitAlertFromMenu(REVERT_TO_SAVED, SaveFileTest::isRevertToSaved);
        confirmation.requireTitle(Strings.get(Strings.CONFIRM_TITLE_REVERT_TO_SAVED));

        return confirmation;
    }

    /** Takes the edit back with Undo, which shows that its undo step was still there. */
    private void requireTheEditAfterTheSave(CleanTitle cleanTitle, String after) {
        assertThat(place()).as(after + ": the edit remains").isEqualTo(UNSAVED_PLACE);
        requireModified(cleanTitle, after);

        undo.undo();
        assertThat(place()).as(after + ": the undo step of the edit remains").isEqualTo(SAVED_PLACE);
        requireClean(cleanTitle, after + ", then Undo");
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
        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TITLE);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.NUMBER_FIELD), NUMBER);
        dialogs.pressOk(dialog);

        // The panel holds the event thread until it closes.
        SwingUtilities.invokeLater(app.menuItemClick(
            SaveAsAction.class.getSimpleName(), item -> item.getAction() instanceof SaveAsAction));

        // The Finder's setting for file extensions decides whether the panel shows this one.
        assertThat(app.cancelSavePanel()).isIn(SUGGESTED_NAME, SUGGESTED_NAME + '.' + SongFormat.savedExtension());
    }
}
