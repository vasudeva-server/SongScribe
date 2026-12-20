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
 * Answers the MusicXML syllabic of each syllable from the syllables given before it in the same
 * script. One instance serves one song, and every syllable of that song must be given in song
 * order.
 */
public final class SyllabicSequence {
    private final EnumMap<Script, SyllableEnd> lastEnd = new EnumMap<>(Script.class);

    /**
     * A carrier is never passed: the syllable before it already says whether its word goes on.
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
