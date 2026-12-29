/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.dom.EditRelay;
import songscribe.dom.SongFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

/**
 * {@link SongFileWriter#write}: what the target holds after a save and after a failed save. The
 * subject is the file system, so the files are real.
 */
class SongFileWriterTest extends UnitTest {

    private static final String OLD_CONTENT = "the file that was there";

    private static final Set<PosixFilePermission> SHARED_WITH_GROUP = PosixFilePermissions.fromString("rw-rw-r--");

    private static final Set<PosixFilePermission> READ_ONLY_FILE = PosixFilePermissions.fromString("r--r--r--");

    private static final Set<PosixFilePermission> READ_ONLY_FOLDER = PosixFilePermissions.fromString("r-xr-xr-x");

    @Test
    void testASaveMakesTheFileThatIsNotThere(@TempDir Path folder) throws IOException {
        var file = folder.resolve("new.musicxml");

        save(file);

        assertHoldsTheSong(file);
        assertOnlyFileIn(folder, file);
    }

    @Test
    void testASaveKeepsThePermissionsOfTheFile(@TempDir Path folder) throws IOException {
        var file = oldFile(folder);
        Files.setPosixFilePermissions(file, SHARED_WITH_GROUP);

        save(file);

        assertHoldsTheSong(file);
        assertThat(Files.getPosixFilePermissions(file)).isEqualTo(SHARED_WITH_GROUP);
        assertOnlyFileIn(folder, file);
    }

    @FunctionalInterface
    private interface LinkTarget {

        /** The file in {@code folder} that the link names. */
        Path in(Path folder) throws IOException;
    }

    private record SymbolicLinkCase(String description, LinkTarget target) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SymbolicLinkCase> symbolicLinkCases() {
        return Stream.of(
            new SymbolicLinkCase("a link to a file is kept and the file is changed", SongFileWriterTest::oldFile),
            new SymbolicLinkCase("a link to no file is kept and the file is made",
                folder -> folder.resolve("new.musicxml"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("symbolicLinkCases")
    void testASaveThroughASymbolicLinkWritesTheFileAndKeepsTheLink(
        SymbolicLinkCase testCase, @TempDir Path folder, @TempDir Path linkFolder) throws IOException {

        var file = testCase.target().in(folder);
        var link = Files.createSymbolicLink(linkFolder.resolve("link.musicxml"), file);

        save(link);

        assertThat(link).isSymbolicLink();
        assertHoldsTheSong(file);
        assertOnlyFileIn(folder, file);
    }

    @Test
    void testASaveThroughTwoLinksToNoFileKeepsBothLinksAndMakesTheFile(
        @TempDir Path folder, @TempDir Path linkFolder) throws IOException {

        var file = folder.resolve("new.musicxml");
        var middle = Files.createSymbolicLink(linkFolder.resolve("middle.musicxml"), linkFolder.relativize(file));
        var link = Files.createSymbolicLink(linkFolder.resolve("link.musicxml"), middle.getFileName());

        save(link);

        assertThat(link).isSymbolicLink();
        assertThat(middle).isSymbolicLink();
        assertHoldsTheSong(file);
        assertOnlyFileIn(folder, file);
    }

    @Test
    void testASaveThroughLinksThatFormACircleFailsAndKeepsThem(@TempDir Path folder) throws IOException {
        var first = folder.resolve("first.musicxml");
        var second = Files.createSymbolicLink(folder.resolve("second.musicxml"), first.getFileName());
        Files.createSymbolicLink(first, second.getFileName());

        assertThatIOException().isThrownBy(() -> save(first));

        assertThat(first).isSymbolicLink();
        assertThat(second).isSymbolicLink();
        assertThat(folder.toFile().list()).hasSize(2);
    }

    @Test
    void testASaveWorksInAFolderThatRefusesANewFile(@TempDir Path folder) throws IOException {
        var file = oldFile(folder);
        var folderPermissions = Files.getPosixFilePermissions(folder);
        Files.setPosixFilePermissions(folder, READ_ONLY_FOLDER);

        try {
            save(file);

            assertHoldsTheSong(file);
        } finally {
            Files.setPosixFilePermissions(folder, folderPermissions);
        }
    }

    @Test
    void testASaveOverAReadOnlyFileFailsAndLeavesItAsItWas(@TempDir Path folder) throws IOException {
        var file = oldFile(folder);
        Files.setPosixFilePermissions(file, READ_ONLY_FILE);

        assertThatIOException().isThrownBy(() -> save(file));

        assertThat(file).hasContent(OLD_CONTENT);
        assertOnlyFileIn(folder, file);
    }

    @Test
    void testASaveOverAFolderFailsAndLeavesNothingBehind(@TempDir Path folder) throws IOException {
        var target = Files.createDirectory(folder.resolve("folder.musicxml"));

        assertThatIOException().isThrownBy(() -> save(target));

        assertThat(target).isEmptyDirectory();
        assertThat(folder.toFile().list()).containsExactly(target.getFileName().toString());
    }

    private static Path oldFile(Path folder) throws IOException {
        return Files.writeString(folder.resolve("old.musicxml"), OLD_CONTENT);
    }

    private static void save(Path file) throws IOException {
        SongFileWriter.write(EditRelay.blankSong(SongFactory.TEST_LINE_WIDTH), file.toFile());
    }

    private static void assertHoldsTheSong(Path file) {
        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success ->
                assertThat(success.format()).isEqualTo(SongFormat.MUSICXML));
    }

    private static void assertOnlyFileIn(Path folder, Path file) {
        assertThat(folder).isDirectoryContaining(file::equals);
        assertThat(folder.toFile().list()).hasSize(1);
    }
}
