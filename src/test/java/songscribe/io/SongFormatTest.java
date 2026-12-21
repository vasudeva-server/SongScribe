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

import java.io.File;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SongFormat}: which format a file name belongs to, and which format a save writes.
 */
class SongFormatTest {

    /**
     * @param fileName the name of the file
     * @param expected the format of the file; null for a file of no format SongScribe opens
     */
    private record FileNameCase(String fileName, @Nullable SongFormat expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("fileNameCases")
    void testAFileIsOfTheFormatItsExtensionNamesWhateverTheCase(FileNameCase testCase) {
        assertThat(SongFormat.of(new File(testCase.fileName()))).isEqualTo(testCase.expected());
    }

    static Stream<FileNameCase> fileNameCases() {
        return Stream.of(
            new FileNameCase("song.musicxml", SongFormat.MUSICXML),
            new FileNameCase("song.xml", SongFormat.MUSICXML),
            new FileNameCase("song.MusicXML", SongFormat.MUSICXML),
            new FileNameCase("song.mssw", SongFormat.LEGACY),
            new FileNameCase("song.MSSW", SongFormat.LEGACY),
            new FileNameCase("song.txt", null),
            new FileNameCase("song", null));
    }

    @Test
    void testEveryExtensionIsLowercaseWithoutTheDot() {
        var extensions = Stream.of(SongFormat.values()).flatMap(format -> format.extensions().stream()).toList();

        assertThat(extensions).isNotEmpty().allSatisfy(extension ->
            assertThat(extension).isLowerCase().doesNotStartWith("."));
    }

    @Test
    void testOnlyMusicXmlIsASaveFormat() {
        assertThat(Stream.of(SongFormat.values()).filter(SongFormat::isSaveFormat)).containsExactly(SongFormat.MUSICXML);
    }
}
