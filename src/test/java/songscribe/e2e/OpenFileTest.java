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
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.ui.action.OpenRecentAction;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.SoftwareLines.withoutSoftware;

/**
 * Opening a file: which file an opened song saves to, and what happens when SongScribe refuses the
 * file.
 * <p>
 * The save format clause of the contract of {@link songscribe.ui.component.ScoreView#openFile}
 * decides which file an opened song saves to. That one alert explains a refusal and the open song
 * stays unmodified, and that a line wider than every page is refused, come from the same contract;
 * the title and the message of each alert come from {@code plans/design-pass-register.md}.
 */
class OpenFileTest extends E2ETest {

    private static final String PAGE_WIDTH_ELEMENT = "<page-width>[^<]*</page-width>";

    /** A line far wider than any page, stated in tenths of a staff space. */
    private static final String WIDER_THAN_THE_PAGE_ELEMENT = "<page-width>100000.00</page-width>";

    /** Distinct from every fixture name, so that only this test's item matches. */
    private static final String RECENT_FILE_NAME = "recently-opened";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @AfterEach
    void forgetTheOpenFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAnOpenedLegacyFileHasNoFileOfItsOwn() throws URISyntaxException {
        score.newSong();
        var legacyFile = Fixtures.legacyFile(SongFixture.ATTACHMENTS_ON_BAR_AND_BREATH_MARK.fileName());

        app.openFile(legacyFile);

        assertThat(app.currentFile()).as("a save cannot write over the legacy file").isNull();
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
        Files.copy(fixtureFile(SongFixture.THREE_NOTES), recentFile);
        app.openFile(recentFile.toFile());
        score.newSong();

        app.clickMenuItem(
            "File > Open Recent > " + RECENT_FILE_NAME,
            item -> item.getAction() instanceof OpenRecentAction && item.getText().contains(RECENT_FILE_NAME));

        assertThat(app.currentFile()).as("the recent item opens its file").isEqualTo(recentFile.toFile());
    }

    @Test
    void testAMusicXmlFileRefusedForItsContentShowsTheInvalidFormatAlertAndTheOpenSongStays(
        @TempDir Path directory) throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var refusedFile = writeCutInHalf(SongFixture.THREE_NOTES, directory.resolve("refused.musicxml"));

        assertThat(openRefusedKeepingTheOpenSong(refusedFile)).as("the alert says the file is not valid MusicXML")
            .isEqualTo(Strings.get(Strings.ALERT_MUSICXML_INVALID, refusedFile.getName()));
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

    /**
     * Opens {@code refusedFile} over the open song, checks that the file-error alert appears and
     * closes, and that the open song stays current and unmodified.
     *
     * @return the message of the alert
     */
    private String openRefusedKeepingTheOpenSong(File refusedFile) {
        var openSong = score.song();
        var cleanTitle = undo.cleanTitle();

        var alert = dialogs.awaitAlert(() -> MainFrame.getInstance().openFile(refusedFile));

        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_FILE_ERROR));
        var message = dialogs.messageOf(alert);

        dialogs.dismissAlert(alert);

        assertThat(dialogs.showingAlerts()).as("the alert is dismissed").isEmpty();
        assertThat(score.song()).as("the song that was open stays the current song").isSameAs(openSong);
        undo.assertUnmodified(cleanTitle, "the refused file");

        return message;
    }

    private static File writeCutInHalf(SongFixture fixture, Path target) throws IOException, URISyntaxException {
        var bytes = Files.readAllBytes(fixtureFile(fixture));

        Files.write(target, Arrays.copyOf(bytes, bytes.length / 2));

        return target.toFile();
    }

    private static Path fixtureFile(SongFixture fixture) throws URISyntaxException {
        return Fixtures.file(fixture.fileName()).toPath();
    }
}
