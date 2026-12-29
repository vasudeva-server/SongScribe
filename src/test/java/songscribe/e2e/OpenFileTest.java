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

import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.Song;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.RecentDocuments;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.prefs.StartupAction;
import songscribe.ui.action.NewAction;
import songscribe.ui.action.OpenAction;
import songscribe.ui.action.OpenRecentAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.MainFrameAccess;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.SoftwareLines.withoutSoftware;

/**
 * Opening a file: which file an opened song saves to, what happens when SongScribe refuses the
 * file, when a file that the system asks for opens, and the warning about a line that is too long,
 * which shows one time for a song.
 * <p>
 * A file that the system asks for while Song Settings, the question about unsaved changes or the
 * native file panel is up opens after that window has closed. OK in Song Settings changes the song
 * that was open, and several files open in the order of the requests.
 * <p>
 * The save format clause of the contract of {@link songscribe.ui.component.ScoreView#openFile}
 * decides which file an opened song saves to. That one alert explains a refusal and the open song
 * stays unmodified, and that a line wider than every page is refused, come from the same contract.
 * The warning about a line that is too long shows one time for a song: that promise comes from
 * {@link songscribe.ui.component.SongDocument#claimOverflowWarning}.
 */
class OpenFileTest extends E2ETest {

    private static final String PAGE_WIDTH_ELEMENT = "<page-width>[^<]*</page-width>";

    /** A line far wider than any page, stated in tenths of a staff space. */
    private static final String WIDER_THAN_THE_PAGE_ELEMENT = "<page-width>100000.00</page-width>";

    /** Distinct from every fixture name, so that only this test's item matches. */
    private static final String RECENT_FILE_NAME = "recently-opened";

    private static final String TYPED_TITLE = "Typed before the request";

    /** The title that {@link SongFixture#TITLE_AND_SUBTITLE} states. */
    private static final String REQUESTED_TITLE = "Rock and roll";

    private static final int OPEN_TIMEOUT_MS = 10_000;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app);

    @AfterEach
    void forgetTheOpenedFiles() {
        app.forgetCurrentFile();
        GuiActionRunner.execute(RecentDocumentsManager::clear);
    }

    @Test
    void testAnOpenedLegacyFileHasNoFileOfItsOwn() throws URISyntaxException {
        score.newSong();
        var legacyFile = Fixtures.legacyFile(SongFixture.ATTACHMENTS_ON_BAR_AND_BREATH_MARK.fileName());

        app.openFile(legacyFile);

        assertThat(app.currentFile()).as("a save cannot write over the legacy file").isNull();
    }

    @Test
    void testTheWarningThatALineDoesNotFitShowsOneTimeForASong() {
        var fixture = SongFixture.OVERFULL_LINE;
        score.loadFixture(fixture);
        dialogs.dismissOverflowWarning();
        var elementsBefore = score.elementCount(ScoreDriver.FIRST_LINE);

        // The line still overflows after this, so its new layout would warn again. The wide syllable
        // can push the second note out of the view, so the selection goes there by key.
        score.selectNote(fixture.at(SongFixture.Place.FIRST_NOTE));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        app.clickMenuItem(AppDriver.actions().deleteAction);
        app.pause();

        assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as("the note is deleted")
            .isLessThan(elementsBefore);
        assertThat(dialogs.showingAlerts()).as("no second warning shows").isEmpty();
    }

    @Test
    void testAnOpenedMusicXmlFileIsTheFileItSavesTo() throws URISyntaxException {
        score.newSong();
        var musicXmlFile = Fixtures.file(SongFixture.THREE_NOTES.fileName());

        app.openFile(musicXmlFile);

        assertThat(app.currentFile()).as("a save writes to the opened file").isEqualTo(musicXmlFile);
    }

    @Test
    void testAnOpenedFileIsListedInOpenRecentAndOpensAgainFromThere(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong();
        var recentFile = directory.resolve(RECENT_FILE_NAME + ".musicxml");
        app.openFile(copyOf(SongFixture.THREE_NOTES, recentFile));
        score.newSong();

        app.clickMenuItem(
            "File > Open Recent > " + RECENT_FILE_NAME,
            item -> item.getAction() instanceof OpenRecentAction && item.getText().contains(RECENT_FILE_NAME));

        assertThat(app.currentFile()).as("the recent item opens its file").isEqualTo(recentFile.toFile());
    }

    @Test
    void testTheStartupActionOpensTheMostRecentSong(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong();
        var recentFile = copyOf(SongFixture.THREE_NOTES, directory.resolve(RECENT_FILE_NAME + ".musicxml"));
        app.openFile(recentFile);
        score.newSong();
        var previousAction = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.STARTUP_ACTION));

        try {
            GuiActionRunner.execute(() -> {
                Prefs.put(PrefsKey.STARTUP_ACTION, StartupAction.OPEN_MOST_RECENT);
                MainFrameAccess.performStartupAction(AppDriver.mainFrame());
            });
            app.robot().waitForIdle();

            assertThat(app.currentFile()).as("the most recent song opens").isEqualTo(recentFile);
        } finally {
            GuiActionRunner.execute(() -> Prefs.put(PrefsKey.STARTUP_ACTION, previousAction));
        }
    }

    @Test
    void testClearMenuInOpenRecentLeavesOnlyTheDisabledPlaceholder(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong();
        app.openFile(copyOf(SongFixture.THREE_NOTES, directory.resolve(RECENT_FILE_NAME + ".musicxml")));

        app.clickMenuItem(AppDriver.actions().clearRecentsAction);
        app.robot().waitForIdle();

        var placeholder = Strings.get(Strings.MENU_FILE_NO_RECENT_DOCUMENTS);
        assertThat(app.isMenuItemEnabled(placeholder, item -> placeholder.equals(item.getText())))
            .as("the menu holds the placeholder, disabled")
            .isFalse();
        assertThat(AppDriver.readOnEventThread(() -> RecentDocumentsManager.getRecents().paths()))
            .as("the list is empty")
            .isEmpty();
    }

    @Test
    void testAFileWithNoNamedSoftwareShowsTheForeignSoftwareAlertAndTheOpenSongStays(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var foreignFile = directory.resolve("foreign.musicxml");
        Files.writeString(foreignFile, withoutSoftware(Files.readString(fixtureFile(SongFixture.THREE_NOTES))));

        assertThat(openRefusedKeepingTheOpenSong(foreignFile.toFile())).as("the alert names no program")
            .isEqualTo(Strings.get(Strings.ALERT_MUSICXML_FOREIGN, Strings.get(Strings.ALERT_MUSICXML_FOREIGN_OTHER)));
    }

    @Test
    void testAFileWiderThanThePageShowsTheLineWidthAlertAndTheOpenSongStays(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var wideFile = directory.resolve("wide.musicxml");
        var document = Files.readString(fixtureFile(SongFixture.THREE_NOTES));
        var wideDocument = document.replaceAll(PAGE_WIDTH_ELEMENT, WIDER_THAN_THE_PAGE_ELEMENT);

        assertThat(wideDocument).as("the fixture states a page width").isNotEqualTo(document);
        Files.writeString(wideFile, wideDocument);

        assertThat(openRefusedKeepingTheOpenSong(wideFile.toFile())).as("the alert says the line is too wide")
            .isEqualTo(Strings.get(Strings.ERROR_LINE_WIDTH_TOO_LARGE));
    }

    @Test
    void testAFileThatNoLongerExistsShowsTheFileNotFoundAlertAndTheOpenSongStays(@TempDir Path directory) {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var missingFile = directory.resolve("missing.musicxml").toFile();

        assertThat(openRefusedKeepingTheOpenSong(missingFile)).as("the alert names the missing file")
            .isEqualTo(Strings.get(Strings.ERROR_FILE_NOT_FOUND, missingFile.getName()));
    }

    @Test
    void testASongRequestedWhileSongSettingsIsOpenWaitsForOkAndOkChangesTheOldSong(@TempDir Path directory)
        throws IOException, URISyntaxException {
        var oldFile = directory.resolve("open.musicxml");
        score.newSong(oldFile.toFile());
        var openSong = currentSong();
        var requestedFile = copyOf(SongFixture.TITLE_AND_SUBTITLE, directory.resolve("requested.musicxml"));
        var dialog = dialogs.openSongSettings();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);

        requestFromTheSystem(requestedFile);
        assertThat(currentSong()).as("the song stays while the dialog is open").isSameAs(openSong);

        dialogs.pressOk(dialog);
        var saveChanges = dialogs.awaitAlert();
        saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressSave(saveChanges);

        assertThat(Files.readString(oldFile)).as("OK changes the old song").contains(TYPED_TITLE);
        assertThat(app.currentFile()).as("the requested song opens").isEqualTo(requestedFile);
        assertThat(currentSong().getMetadata().title().text()).as("the requested song keeps its own title")
            .isEqualTo(REQUESTED_TITLE);
    }

    @Test
    void testTwoSongsRequestedWhileSongSettingsIsOpenOpenInTheirOrderAfterCancel(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong();
        var firstFile = copyOf(SongFixture.THREE_NOTES, directory.resolve("first.musicxml"));
        var secondFile = copyOf(SongFixture.TITLE_AND_SUBTITLE, directory.resolve("second.musicxml"));
        var dialog = dialogs.openSongSettings();

        requestFromTheSystem(firstFile);
        requestFromTheSystem(secondFile);
        dialogs.pressCancel(dialog);

        var newestFirst = new RecentDocuments(List.of(secondFile.toPath(), firstFile.toPath())).paths();

        assertThat(app.currentFile()).as("the song of the last request stays").isEqualTo(secondFile);
        assertThat(AppDriver.readOnEventThread(() -> RecentDocumentsManager.getRecents().paths()))
            .as("both files open, in the order of the requests")
            .startsWith(newestFirst.toArray(Path[]::new));
    }

    @Test
    void testASongRequestedWhileNewAsksAboutUnsavedChangesOpensAfterTheAnswer(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong();
        score.buildNotes(AppDriver.quarterNoteAction(), ScoreDriver.MIDDLE_STAFF_LINE);
        var openSong = currentSong();
        var requestedFile = copyOf(SongFixture.THREE_NOTES, directory.resolve("requested.musicxml"));
        var saveChanges = dialogs.awaitAlertFromMenu("File > New", item -> item.getAction() instanceof NewAction);

        requestFromTheSystem(requestedFile);
        assertThat(currentSong()).as("the song stays while the question is open").isSameAs(openSong);
        assertThat(dialogs.showingAlerts()).as("the request asks no second question").hasSize(1);

        dialogs.pressButtonWithKey(saveChanges, Strings.BUTTON_DONT_SAVE);

        assertThat(app.currentFile()).as("the requested song replaces the blank one").isEqualTo(requestedFile);
    }

    private record FilePanelCase(String description, Class<? extends UIAction> actionClass, Consumer<AppDriver> cancel) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<FilePanelCase> filePanelCases() {
        return Stream.of(
            new FilePanelCase("the save panel", SaveAsAction.class, AppDriver::cancelSavePanel),
            new FilePanelCase("the open panel", OpenAction.class, AppDriver::cancelOpenPanel));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("filePanelCases")
    void testASongRequestedWhileANativeFilePanelIsOpenOpensAfterThePanelCloses(
        FilePanelCase testCase, @TempDir Path directory) throws IOException, URISyntaxException {
        score.newSong();
        var openSong = currentSong();
        var requestedFile = copyOf(SongFixture.THREE_NOTES, directory.resolve("requested.musicxml"));
        var actionClass = testCase.actionClass();

        // The panel holds the event thread until it closes.
        SwingUtilities.invokeLater(app.menuItemClick(
            actionClass.getSimpleName(), item -> actionClass.isInstance(item.getAction())));
        requestFromTheSystem(requestedFile);
        assertThat(currentSong()).as("the song stays while the panel is open").isSameAs(openSong);

        testCase.cancel().accept(app);
        awaitCurrentFile(requestedFile);

        assertThat(app.currentFile()).as("the requested song opens").isEqualTo(requestedFile);
    }

    /** AWT queues the request in the same way when the user double-clicks a file in the Finder. */
    private static void requestFromTheSystem(File file) {
        SwingUtilities.invokeLater(() -> MainFrameAccess.openRequestedFiles(AppDriver.mainFrame(), List.of(file)));
    }

    private Song currentSong() {
        return AppDriver.readOnEventThread(score::song);
    }

    /** The native panel closes in its own time, and no event of the event queue shows it. */
    private void awaitCurrentFile(File file) {
        Pause.pause(new Condition("the current file is " + file.getName()) {
            @Override
            public boolean test() {
                return file.equals(app.currentFile());
            }
        }, Timeout.timeout(OPEN_TIMEOUT_MS));
    }

    private static File copyOf(SongFixture fixture, Path target) throws IOException, URISyntaxException {
        return Files.copy(fixtureFile(fixture), target).toFile();
    }

    /**
     * Opens {@code refusedFile} over the open song, checks that the file-error alert appears and
     * closes, and that the open song stays current and unmodified.
     *
     * @return the message of the alert
     */
    private String openRefusedKeepingTheOpenSong(File refusedFile) {
        var openSong = currentSong();
        var cleanTitle = undo.cleanTitle();

        var alert = dialogs.awaitAlert(() -> AppDriver.mainFrame().openFile(refusedFile));

        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_FILE_ERROR));
        var message = dialogs.messageOf(alert);

        dialogs.dismissAlert(alert);

        assertThat(dialogs.showingAlerts()).as("the alert is dismissed").isEmpty();
        assertThat(currentSong()).as("the song that was open stays the current song").isSameAs(openSong);
        undo.assertUnmodified(cleanTitle, "the refused file");

        return message;
    }

    private static Path fixtureFile(SongFixture fixture) throws URISyntaxException {
        return Fixtures.file(fixture.fileName()).toPath();
    }
}
