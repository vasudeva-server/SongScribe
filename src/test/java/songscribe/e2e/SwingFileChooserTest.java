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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;

import com.formdev.flatlaf.FlatSystemProperties;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.JFileChooserFixture;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.OpenAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The file windows as Swing draws them, which the app shows where no native window is available.
 * These windows add no extension to a name, so Save As asks its own question before it replaces the
 * file that the added extension names. The test turns the native windows off, because it cannot
 * press a button of one.
 */
class SwingFileChooserTest extends E2ETest {

    private static final String CHOSEN_NAME = "song";

    private static final String SAVED_NAME = CHOSEN_NAME + ".musicxml";

    private static final String UNTOUCHED_CONTENT = "the file Save As must not write";

    /** What a written MusicXML file holds and {@link #UNTOUCHED_CONTENT} does not. */
    private static final String WRITTEN_FILE_MARKER = "score-partwise";

    private static final int CHOOSER_TIMEOUT_MS = 10_000;

    private final DialogDriver dialogs = new DialogDriver(app);

    private @Nullable String useSystemFileChooser = null;

    private Map<String, String> storedFileDialogState = Map.of();

    @BeforeEach
    void useTheSwingWindows() {
        useSystemFileChooser = System.getProperty(FlatSystemProperties.USE_SYSTEM_FILE_CHOOSER);
        System.setProperty(FlatSystemProperties.USE_SYSTEM_FILE_CHOOSER, Boolean.FALSE.toString());
        storedFileDialogState = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.FILE_DIALOG_STATE));
        score.newSong();
    }

    @AfterEach
    void restoreTheWindowsAndForgetTheCurrentFile() {
        if (useSystemFileChooser == null) {
            System.clearProperty(FlatSystemProperties.USE_SYSTEM_FILE_CHOOSER);
        } else {
            System.setProperty(FlatSystemProperties.USE_SYSTEM_FILE_CHOOSER, useSystemFileChooser);
        }

        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.FILE_DIALOG_STATE, storedFileDialogState));
        app.forgetCurrentFile();
    }

    @Test
    void testReplaceAtTheSaveAsQuestionWritesTheFileThatTheAddedExtensionNames(@TempDir Path directory)
        throws IOException {
        var file = existingFile(directory);
        var chooser = chooseInSaveAs(directory);

        var question = dialogs.awaitAlert();
        question.requireTitle(Strings.get(Strings.DIALOG_SAVE_AS_TITLE));
        assertThat(dialogs.messageOf(question))
            .isEqualTo(Strings.get(Strings.CONFIRM_REPLACE_FILE, SAVED_NAME));
        dialogs.pressButtonWithKey(question, Strings.BUTTON_REPLACE);

        assertThat(isShowing(chooser)).as("the window closes").isFalse();
        assertThat(Files.readString(file)).as("Replace writes the file").contains(WRITTEN_FILE_MARKER);
        assertThat(app.currentFile()).isEqualTo(file.toFile());
    }

    @Test
    void testCancelAtTheSaveAsQuestionReturnsToTheWindowAndWritesNothing(@TempDir Path directory)
        throws IOException {
        var file = existingFile(directory);
        var chooser = chooseInSaveAs(directory);

        dialogs.pressCancel(dialogs.awaitAlert());

        assertThat(isShowing(chooser)).as("the window stays open").isTrue();
        chooser.cancel();
        app.robot().waitForIdle();
        assertThat(Files.readString(file)).as("the file is not written").isEqualTo(UNTOUCHED_CONTENT);
        assertThat(app.currentFile()).as("the song has no file").isNull();
    }

    @Test
    void testTheOpenWindowStartsInTheFolderOfTheLastSaveAs(@TempDir Path directory) throws IOException {
        var chooser = chooseInSaveAs(directory);
        assertThat(isShowing(chooser)).as("the Save As window closes").isFalse();

        var openChooser = openChooser(OpenAction.class);
        var folder = GuiActionRunner.execute(() -> openChooser.target().getCurrentDirectory());

        assertThat(Files.isSameFile(Objects.requireNonNull(folder).toPath(), directory)).as("the window starts in " + directory).isTrue();
        openChooser.cancel();
    }

    @Test
    void testTheOpenWindowOffersAllSupportedFilesFirstThenEachFormat() {
        var chooser = openChooser(OpenAction.class);
        var descriptions = GuiActionRunner.execute(() -> {
            JFileChooser target = chooser.target();

            return Arrays.stream(target.getChoosableFileFilters()).map(FileFilter::getDescription).toList();
        });

        assertThat(descriptions).containsExactly(
            description(Strings.FILTER_ALL_SUPPORTED, "*.musicxml, *.xml, *.mssw"),
            description(Strings.FILTER_MUSICXML, "*.musicxml, *.xml"),
            description(Strings.FILTER_SONGSCRIBE, "*.mssw"));
        chooser.cancel();
    }

    // A closed window leaves the chooser visible, so AssertJ's requireVisible cannot tell the two apart
    private static boolean isShowing(JFileChooserFixture chooser) {
        return AppDriver.readOnEventThread(chooser.target()::isShowing);
    }

    private static String description(String nameKey, String patterns) {
        return Strings.get(Strings.FILTER_DESCRIPTION, Strings.get(nameKey), patterns);
    }

    private static Path existingFile(Path directory) throws IOException {
        return Files.writeString(directory.resolve(SAVED_NAME), UNTOUCHED_CONTENT);
    }

    /** Chooses {@link #CHOSEN_NAME}, which lacks the saved extension, in {@code directory}. */
    private JFileChooserFixture chooseInSaveAs(Path directory) {
        var chooser = openChooser(SaveAsAction.class);
        chooser.fileNameTextBox().setText(directory.resolve(CHOSEN_NAME).toString());
        chooser.approve();
        app.robot().waitForIdle();

        return chooser;
    }

    /** Clicks the File menu's item for {@code actionClass}, and gives the window that it shows. */
    private JFileChooserFixture openChooser(Class<? extends UIAction> actionClass) {
        SwingUtilities.invokeLater(app.menuItemClick(
            actionClass.getSimpleName(), item -> actionClass.isInstance(item.getAction())));

        return JFileChooserFinder.findFileChooser().withTimeout(CHOOSER_TIMEOUT_MS).using(app.robot());
    }
}
