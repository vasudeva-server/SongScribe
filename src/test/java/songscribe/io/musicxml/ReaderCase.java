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

package songscribe.io.musicxml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import songscribe.dom.SongFactory;
import songscribe.dom.SongLoad;
import songscribe.io.LegacySongLoader;
import songscribe.io.SongLoadResult;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;

/**
 * A reader and the document it reads, for a test of what every load does with the same content.
 *
 * @param description the case, as the test's display name
 * @param read        reads the document
 */
record ReaderCase(String description, Read read) {

    /** Reads one document, writing it under {@code directory} where the reader needs a file. */
    @FunctionalInterface
    interface Read {
        SongLoad.LoadedSong from(Path directory) throws Exception;
    }

    /** One case for each reader, each of which opens its document. */
    static Stream<ReaderCase> ofEachReader(String musicXmlDocument, String legacyDocument) {
        return Stream.of(
            new ReaderCase("the MusicXML reader", _ -> parseResult(musicXmlDocument)),
            new ReaderCase("the legacy reader", directory -> readLegacy(directory, legacyDocument)));
    }

    private static SongLoad.LoadedSong readLegacy(Path directory, String document) throws Exception {
        var file = directory.resolve("legacy.mssw");
        Files.writeString(file, document);

        var result = LegacySongLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH);

        assertThat(result).isInstanceOf(SongLoadResult.Success.class);

        return ((SongLoadResult.Success) result).loaded();
    }

    @Override
    public String toString() {
        return description;
    }
}
