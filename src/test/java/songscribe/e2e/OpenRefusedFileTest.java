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
import org.semver4j.Semver;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.Version;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.SoftwareLines.writtenBySongScribe;

/**
 * Opening a file that SongScribe refuses: the alert the user sees, and the song that stays open
 * afterward.
 */
class OpenRefusedFileTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @AfterEach
    void forgetTheOpenFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testARefusedFileShowsTheFileErrorAlertAndTheOpenSongStays(@TempDir Path directory)
        throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var refusedFile = writeCutInHalf(SongFixture.THREE_NOTES, directory.resolve("refused.musicxml"));

        assertThat(openRefusedKeepingTheOpenSong(refusedFile)).as("the alert names the file")
            .contains(refusedFile.getName());
    }

    @Test
    void testAFileOfANewerSongScribeMajorVersionShowsTheNewerVersionAlertAndTheOpenSongStays(
        @TempDir Path directory) throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var newerFile = writeFromNextMajorVersion(SongFixture.THREE_NOTES, directory.resolve("newer.musicxml"));

        assertThat(openRefusedKeepingTheOpenSong(newerFile)).as("the alert says the file is from a newer version")
            .contains(Strings.get(Strings.ERROR_FILE_OPEN_NEWER_VERSION));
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

        alert.okButton().click();
        app.robot().waitForIdle();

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

    private static File writeFromNextMajorVersion(SongFixture fixture, Path target)
        throws IOException, URISyntaxException {
        var nextMajor = new Semver(Version.PUBLIC_VERSION).nextMajor().getVersion();

        Files.writeString(target, writtenBySongScribe(Files.readString(fixtureFile(fixture)), nextMajor));

        return target.toFile();
    }

    private static Path fixtureFile(SongFixture fixture) throws URISyntaxException {
        return Fixtures.file(fixture.fileName()).toPath();
    }
}
