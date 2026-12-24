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

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongTitle;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The path from an edit to the save confirmation: a real click inserts a note with no lyric, the
 * linter reports it, and Save, Save As and the close of the window then ask before they write.
 * "No" writes nothing, leaves the window's current file as it was and keeps the Messages panel's
 * rows; "Yes" writes the file. A song with no title gets a warning instead. The checks are
 * unit-tested.
 */
class SaveBlockedByLintTest extends E2ETest {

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
    void testNoOnSaveWritesNothingAndKeepsTheCurrentFileTheModifiedStateAndTheRows(@TempDir Path directory)
        throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        dialogs.pressNo(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(score.scoreView().getDocument().getFile()).as("the current file is unchanged")
            .isEqualTo(file.toFile());
        assertThat(undo.isModified()).as("the song is still unsaved").isTrue();
        assertThat(panel.rowCount()).as("No on Save keeps the rows").isEqualTo(rows);
    }

    @Test
    void testYesOnSaveWritesTheFile(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);

        dialogs.pressYes(confirmationOf(SaveAction.class));

        assertThat(Files.readString(file)).as("the file is written").contains(WRITTEN_FILE_MARKER);
        assertThat(undo.isModified()).as("the song is saved").isFalse();
    }

    @Test
    void testNoOnSaveAsWritesNothingAndKeepsTheRows(@TempDir Path directory) throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);
        var rows = panel.rowCount();

        dialogs.pressNo(confirmationOf(SaveAsAction.class));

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
        dialogs.pressNo(closeAlert);

        assertThat(Files.readString(file)).as("No on the close writes nothing").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(panel.rowCount()).as("No on the close keeps the rows").isEqualTo(rows);
    }

    @Test
    void testSaveOfASongWithNoTitleWarnsBeforeAnyQuestionAndWritesNothing(@TempDir Path directory)
        throws IOException {
        var file = openAFileWithANoteWithNoLyric(directory);

        // The dialogs cannot empty a title, so this is the song of a file changed outside SongScribe.
        GuiActionRunner.execute(() -> {
            var song = score.song();
            var metadata = song.getMetadata();
            song.setMetadata(new SongMetadata(
                metadata.number(), new SongTitle(""), metadata.subtitle(), metadata.attribution()));
        });

        var warning = confirmationOf(SaveAction.class);
        warning.requireMessage(Strings.get(Strings.ALERT_OUTPUT_SAVE_WITHOUT_TITLE));
        warning.okButton().click();

        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(undo.isModified()).as("the song is still unsaved").isTrue();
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
}
