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

package songscribe.dom;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A song written in a notation that names elements, so that a test counts no element indexes.
 *
 * <p>The notation is the grammar of {@link SongFactory#addCompactElements}, with two additions:
 * {@code /} ends a line, and a token may end in {@code #name}, which names its element.
 */
record NotatedSong(Song song, Map<String, ElementLocation> tags) {

    private static final String LINE_BREAK = "/";
    private static final String TAG_SEPARATOR = "#";

    static NotatedSong of(String notation) {
        var tags = new HashMap<String, ElementLocation>();
        var song = SongFactory.compactSong(Key.NO_ACCIDENTALS, (lineIndex, line, token) -> {
            var parts = token.split(TAG_SEPARATOR, 2);

            if (parts.length > 1) {
                tags.put(parts[1], new ElementLocation(lineIndex, line.getElements().size()));
            }

            return SongFactory.compactElement(parts[0]);
        }, notation.split(LINE_BREAK, -1));

        return new NotatedSong(song, tags);
    }

    /**
     * @throws AssertionError when the notation names no element {@code tag}
     */
    ElementLocation at(String tag) {
        var location = tags.get(tag);

        assertThat(location).as("the notation names an element %s", tag).isNotNull();

        return location;
    }
}
