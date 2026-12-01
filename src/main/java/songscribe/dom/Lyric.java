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

import java.util.List;

/**
 * A per-note lyric: either a syllable, or a text-less carrier of a melisma.
 *
 * <p>A syllable bears text, so erasing a syllable removes its {@link Lyric} rather than storing
 * one with blank text.
 */
public sealed interface Lyric permits Lyric.Syllable, Lyric.Carrier {

    /**
     * Compound-word boundary marker: a non-breaking hyphen (U+2011) appended to a syllable's
     * text signals that the syllable joins the next via SongScribe's {@code =}/{@code +}
     * operator. Shared by every serializer.
     */
    String COMPOUND_WORD_MARKER = "‑";

    /** Legacy compound marker (zero-width space, U+200B); still recognized on load. */
    String LEGACY_COMPOUND_WORD_MARKER = "​";

    List<String> COMPOUND_WORD_MARKERS = List.of(COMPOUND_WORD_MARKER, LEGACY_COMPOUND_WORD_MARKER);

    Song.Script script();

    boolean sustainsMelisma();

    /**
     * Only meaningful for a syllable that continues its word; callers apply it only to such a
     * syllable.
     */
    static StrippedText stripCompoundMarker(String text) {
        for (var marker : COMPOUND_WORD_MARKERS) {
            if (text.endsWith(marker)) {
                return new StrippedText(text.substring(0, text.length() - marker.length()), true);
            }
        }

        return new StrippedText(text, false);
    }

    record Syllable(Song.Script script, SyllableText text, SyllableEnd end) implements Lyric {

        @Override
        public boolean sustainsMelisma() {
            return end == SyllableEnd.MELISMA;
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

        public Carrier withEnd(End end) {
            return this.end == end ? this : new Carrier(script, end);
        }

        public enum End { CONTINUES, STOPS }
    }

    record StrippedText(String text, boolean hadMarker) {}

    /**
     * The MusicXML {@code <extend>} value of a lyric.
     */
    enum Extend { NONE, START, STOP, CONTINUE }

    enum Syllabic { SINGLE, BEGIN, MIDDLE, END }
}
