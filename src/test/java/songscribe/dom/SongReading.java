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
package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.io.XmlFixtures;

/**
 * A whole song as it is at one moment, for a test that an undo or a refusal leaves the song as it
 * was.
 *
 * <p>The document covers every value that a file keeps. The lines and the elements are compared as
 * the same objects, because the selection finds an element by its identity: a song with equal but
 * new elements is not restored.
 *
 * @param document the MusicXML document of the song
 */
record SongReading(List<LineReading> lines, String document) {

    /**
     * @param ownKey null when the line inherits its key
     */
    private record LineReading(Line line, List<StaffElement> elements, @Nullable Key ownKey, Key runningKey) {

        static LineReading from(Line line) {
            return new LineReading(line, List.copyOf(line.getElements()), line.getKey(), line.getRunningKey());
        }
    }

    /** The type of each element of {@code run}, in order. */
    static List<ElementType> typesOf(StaffElementRun run) {
        return Stream.iterate(0, index -> index < run.elementCount(), index -> index + 1)
            .map(index -> run.getElement(index).getType())
            .toList();
    }

    static SongReading from(Song song) {
        return new SongReading(
            song.getLines().stream().map(LineReading::from).toList(), XmlFixtures.musicXmlDocument(song));
    }
}
