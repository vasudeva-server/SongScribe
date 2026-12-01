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

/**
 * What {@link LyricChain#write} writes on one element: an erasure, a carrier or a syllable.
 */
public sealed interface LyricWrite permits LyricWrite.Erase, LyricWrite.Stored {

    /**
     * Whitespace-only text erases the syllable exactly as an empty string does.
     */
    static LyricWrite syllable(String rawText, SyllableEnd end) {
        var text = SyllableText.of(rawText);
        return text == null ? new Erase() : new Syllable(text, end);
    }

    /**
     * A write that removes the element's lyric.
     */
    record Erase() implements LyricWrite {}

    /**
     * A write that stores a lyric on the element.
     */
    sealed interface Stored extends LyricWrite permits LyricWrite.Carrier, LyricWrite.Syllable {
        Lyric lyric(Song.Script script);
    }

    /**
     * A write that stores a text-less carrier of a melisma.
     */
    record Carrier(Lyric.Carrier.End end) implements Stored {
        @Override
        public Lyric lyric(Song.Script script) {
            return new Lyric.Carrier(script, end);
        }
    }

    /**
     * A write that stores a syllable.
     */
    record Syllable(SyllableText text, SyllableEnd end) implements Stored {
        @Override
        public Lyric lyric(Song.Script script) {
            return new Lyric.Syllable(script, text, end);
        }
    }
}
