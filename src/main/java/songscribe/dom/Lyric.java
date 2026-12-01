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
 * A per-note lyric: either a syllable, or a text-less carrier of a melisma.
 *
 * <p>A syllable bears text, so erasing a syllable removes its {@link Lyric} rather than storing
 * one with blank text.
 */
public sealed interface Lyric permits Lyric.Syllable, Lyric.Carrier {

    Song.Script script();

    boolean sustainsMelisma();

    Lyric withMelismaClosed();

    /**
     * A syllable whose end starts a melisma or continues its word. The elements a span covers are
     * sung on the syllable that opened it, so they hold no syllable of their own.
     */
    boolean opensLyricSpan();

    record Syllable(Song.Script script, SyllableText text, SyllableEnd end) implements Lyric {

        @Override
        public boolean sustainsMelisma() {
            return end.startsMelisma();
        }

        @Override
        public Lyric withMelismaClosed() {
            return sustainsMelisma() ? withEnd(SyllableEnd.WORD_END) : this;
        }

        @Override
        public boolean opensLyricSpan() {
            return end.opensLyricSpan();
        }

        public Syllable withEnd(SyllableEnd end) {
            return this.end == end ? this : new Syllable(script, text, end);
        }
    }

    record Carrier(Song.Script script, End end) implements Lyric {

        @Override
        public boolean sustainsMelisma() {
            return end == End.CONTINUES;
        }

        @Override
        public Lyric withMelismaClosed() {
            return sustainsMelisma() ? withEnd(End.STOPS) : this;
        }

        @Override
        public boolean opensLyricSpan() {
            return false;
        }

        public Carrier withEnd(End end) {
            return this.end == end ? this : new Carrier(script, end);
        }

        public enum End { CONTINUES, STOPS }
    }

}
