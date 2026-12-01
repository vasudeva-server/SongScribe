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
import java.util.Map;

/**
 * Walks a song's elements in song order and answers the MusicXML syllabic of each syllable.
 */
public final class SyllabicSequence {
    private final EnumMap<Song.Script, SyllableEnd> lastEnd = new EnumMap<>(Song.Script.class);

    /**
     * Called once for every element of every line, in order, repeats included.
     *
     * @return the syllabic of each syllable on {@code element}, keyed by script
     */
    public Map<Song.Script, Lyric.Syllabic> advance(StaffElement element) {
        var syllabics = new EnumMap<Song.Script, Lyric.Syllabic>(Song.Script.class);

        // A word does not run across a repeat.
        if (!element.getType().bearsLyricChain()) {
            lastEnd.clear();
            return syllabics;
        }

        // A carrier changes nothing: it follows a MELISMA syllable, which already ended the word.
        for (var lyric : element.getLyrics()) {
            if (lyric instanceof Lyric.Syllable syllable) {
                var script = syllable.script();
                var end = syllable.end();
                syllabics.put(script, end.syllabicAfter(lastEnd.get(script)));
                lastEnd.put(script, end);
            }
        }

        return syllabics;
    }
}
