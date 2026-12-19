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

import java.util.EnumMap;

/**
 * Walks a song's elements in song order and answers the MusicXML syllabic of each syllable.
 */
public final class SyllabicSequence {
    private final EnumMap<Script, SyllableEnd> lastEnd = new EnumMap<>(Script.class);

    /**
     * Called once for every syllable of every line, in song order. A carrier is never passed: it
     * changes nothing, because the syllable before it already says whether its word goes on.
     *
     * @return the syllabic of {@code syllable}, which stands in {@code script}
     */
    public Syllabic advance(Script script, Lyric.Syllable syllable) {
        var end = syllable.end();
        var syllabic = end.syllabicAfter(lastEnd.get(script));
        lastEnd.put(script, end);

        return syllabic;
    }
}
