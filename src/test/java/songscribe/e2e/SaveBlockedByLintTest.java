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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import javax.swing.UIManager;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.lint.LintRule;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The path from an edit to the save confirmation: a real click inserts a note with no lyric, the
 * linter reports it, and Save, Save As and the close of the window then ask before they write.
 * "No" writes nothing, leaves the window's current file as it was and keeps the Messages panel's
 * rows; "Yes" writes the file. The
 * checks are unit-tested; which rule blocks what is a declaration in {@link LintRule}.
 */
class SaveBlockedByLintTest extends E2ETest {

    private static final String UNTOUCHED_CONTENT = "the file Save must not write";

    /** What a written MusicXML file holds and {@link #UNTOUCHED_CONTENT} does not. */
    private static final String WRITTEN_FILE_MARKER = "score-partwise";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    @AfterEach
    void forgetTheCurrentFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testNoOnSaveWritesNothingAndKeepsTheCurrentFileTheModifiedStateAndTheRows(@TempDir Path directory)
        throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        saveThroughTheMenuAnswering(UIManager.getString("OptionPane.noButtonText"));

        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(MainFrame.getInstance().getCurrentFile()).as("the current file is unchanged")
            .isEqualTo(file.toFile());
        assertThat(UndoDriver.isModified()).as("the song is still unsaved").isTrue();
        assertThat(panel.rowCount()).as("No on Save keeps the rows").isEqualTo(rows);
    }

    @Test
    void testYesOnSaveWritesTheFile(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);

        saveThroughTheMenuAnswering(UIManager.getString("OptionPane.yesButtonText"));

        assertThat(Files.readString(file)).as("the file is written").contains(WRITTEN_FILE_MARKER);
        assertThat(UndoDriver.isModified()).as("the song is saved").isFalse();
    }

    @Test
    void testNoOnSaveAsWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        var saveAsItem = GuiActionRunner.execute(
            () -> AppDriver.findMenuItem(null, item -> item.getAction() instanceof SaveAsAction));
        assertThat(saveAsItem).as("the File menu has a Save As item").isNotNull();
        var saveAsAlert = dialogs.awaitAlert(saveAsItem::doClick);
        saveAsAlert.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));
        dialogs.pressButton(saveAsAlert, Objects.requireNonNull(UIManager.getString("OptionPane.noButtonText")));

        assertThat(Files.readString(file)).as("No on Save As writes nothing").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(panel.rowCount()).as("No on Save As keeps the rows").isEqualTo(rows);
    }

    @Test
    void testNoOnTheWindowCloseWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        // "Don't Save" here quits the process; "Save" leads to the lint confirmation, and its "No"
        // cancels the quit.
        var frame = MainFrame.getInstance();
        var saveChanges = dialogs.awaitAlert(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressButton(saveChanges, Strings.get(Strings.BUTTON_SAVE));
        var closeAlert = dialogs.awaitAlert();
        closeAlert.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));
        dialogs.pressButton(closeAlert, Objects.requireNonNull(UIManager.getString("OptionPane.noButtonText")));

        assertThat(Files.readString(file)).as("No on the close writes nothing").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(panel.rowCount()).as("No on the close keeps the rows").isEqualTo(rows);
    }

    /**
     * Makes {@code file}, holding {@link #UNTOUCHED_CONTENT}, the window's current file, then
     * inserts a note with no lyric, which the missing-lyric rule flags.
     */
    private Path openAFileWithANoteWithNoLyric(Path directory) throws IOException {
        score.newSong();
        panel.showMessagesPanel();

        var file = directory.resolve("blocked.musicxml");
        Files.writeString(file, UNTOUCHED_CONTENT);
        GuiActionRunner.execute(() -> MainFrame.getInstance().setCurrentFile(file.toFile()));

        score.buildNotes(Actions.QUARTER_NOTE_ACTION, ScoreDriver.MIDDLE_STAFF_LINE);

        assertThat(GuiActionRunner.execute(() -> score.scoreView().getLintReport().hasFlag(LintRule.Flag.BLOCKS_OUTPUT)))
            .as("the note the click inserted has no lyric")
            .isTrue();

        return file;
    }

    /**
     * Clicks the File menu's Save item and answers the confirmation it shows by pressing the
     * button labeled {@code buttonText}.
     */
    private void saveThroughTheMenuAnswering(@Nullable String buttonText) {
        assertThat(buttonText).isNotNull();

        var saveItem = GuiActionRunner.execute(
            () -> AppDriver.findMenuItem(null, item -> item.getAction() instanceof SaveAction));
        assertThat(saveItem).as("the File menu has a Save item").isNotNull();

        var alert = dialogs.awaitAlert(saveItem::doClick);
        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_SAVE));
        dialogs.pressButton(alert, buttonText);
    }
}
