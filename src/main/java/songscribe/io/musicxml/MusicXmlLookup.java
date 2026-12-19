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

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * The reading direction of a table between SongScribe values of a closed enum and their MusicXML
 * values, derived from the writing direction so that the reader accepts exactly what the writer
 * writes.
 *
 * <p>A mapping class holds its lookup in a static field, so a table that cannot be read back
 * stops that class from loading, and with it every read and write of a MusicXML file.
 *
 * @param <E> the SongScribe enum
 * @param <V> the MusicXML value, compared by {@code equals}
 */
final class MusicXmlLookup<E extends Enum<E>, V> {

    private final Map<V, E> readingTable;

    /**
     * @param written the values the table writes; a value outside them reads back as nothing
     * @param write   the MusicXML value written for each of {@code written}
     * @throws IllegalStateException when two of {@code written} write equal MusicXML values, which
     *     no reader could tell apart
     */
    MusicXmlLookup(Collection<E> written, Function<? super E, ? extends V> write) {
        var table = new HashMap<V, E>();

        for (var value : written) {
            var musicXml = write.apply(value);
            var earlier = table.putIfAbsent(musicXml, value);

            if (earlier != null) {
                throw new IllegalStateException(earlier + " and " + value + " both write " + musicXml);
            }
        }

        readingTable = Map.copyOf(table);
    }

    /**
     * @param element the element or attribute that stated {@code musicXml}, which the refusal names
     * @invariant for each value {@code e} that the lookup was built with, passing
     *     {@code write(e)} returns {@code e}
     * @throws DamagedDocumentException for a value that is not the written value of any of them
     */
    E read(V musicXml, TagName element) throws DamagedDocumentException {
        var value = readingTable.get(musicXml);

        if (value == null) {
            throw DocumentValidation.corrupt("unrecognised {} value: '{}'", element, musicXml);
        }

        return value;
    }
}
