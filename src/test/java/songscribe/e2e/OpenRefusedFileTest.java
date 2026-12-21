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
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.semver4j.Semver;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.Version;
import songscribe.io.musicxml.SoftwareLines;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.SoftwareLines.withSoftware;
import static songscribe.io.musicxml.SoftwareLines.writtenBySongScribe;

/**
 * Opening a file that SongScribe refuses: the alert the user sees, and the song that stays open
 * afterward.
 */
class OpenRefusedFileTest extends E2ETest {

    private static final String PAGE_WIDTH_ELEMENT = "<page-width>[^<]*</page-width>";

    /** A line far wider than any page, stated in tenths of a staff space. */
    private static final String WIDER_THAN_THE_PAGE_ELEMENT = "<page-width>100000.00</page-width>";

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

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {".musicxml", ".mssw"})
    void testAFileThatDoesNotExistShowsTheFileNotFoundAlertAndTheOpenSongStays(
        String extension, @TempDir Path directory) {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var missingFile = directory.resolve("missing" + extension).toFile();

        assertThat(openRefusedKeepingTheOpenSong(missingFile)).as("the alert names the missing file")
            .isEqualTo(Strings.get(Strings.ERROR_FILE_NOT_FOUND, missingFile.getName()));
    }

    private record SoftwareCase(String description, UnaryOperator<String> rewrite) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SoftwareCase> foreignSoftwareCases() {
        return Stream.of(
            new SoftwareCase("a blank software line", document -> withSoftware(document, "")),
            new SoftwareCase("no software line", SoftwareLines::withoutSoftware)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foreignSoftwareCases")
    void testAFileWithNoNamedSoftwareShowsTheForeignSoftwareAlertAndTheOpenSongStays(
        SoftwareCase testCase, @TempDir Path directory) throws IOException, URISyntaxException {
        score.newSong(directory.resolve("open.musicxml").toFile());

        var foreignFile = directory.resolve("foreign.musicxml");
        Files.writeString(foreignFile, testCase.rewrite().apply(Files.readString(fixtureFile(SongFixture.THREE_NOTES))));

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
