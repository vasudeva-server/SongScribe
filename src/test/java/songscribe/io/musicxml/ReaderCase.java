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

import java.util.stream.Stream;

import songscribe.dom.SongLoad;

import static songscribe.io.XmlFixtures.readLegacy;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;

/**
 * A reader and the document it reads, for a test of what every load does with the same content.
 *
 * @param description the case, as the test's display name
 * @param read        reads the document
 */
record ReaderCase(String description, Read read) {

    @FunctionalInterface
    interface Read {
        SongLoad.LoadedSong load() throws Exception;
    }

    /** One case for each reader, each of which opens its document. */
    static Stream<ReaderCase> ofEachReader(String musicXmlDocument, String legacyDocument) {
        return Stream.of(
            new ReaderCase("the MusicXML reader", () -> parseResult(musicXmlDocument)),
            new ReaderCase("the legacy reader", () -> readLegacy(legacyDocument)));
    }

    @Override
    public String toString() {
        return description;
    }
}
