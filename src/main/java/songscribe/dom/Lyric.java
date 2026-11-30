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

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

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

    Extend extend();

    static boolean syllabicContinues(Syllabic syllabic) {
        return syllabic == Syllabic.BEGIN || syllabic == Syllabic.MIDDLE;
    }

    static boolean isCarrier(Extend extend) {
        return extend == Extend.STOP || extend == Extend.CONTINUE;
    }

    /**
     * Only meaningful for a syllable that continues into the next ({@link #syllabicContinues});
     * callers guard on that before applying it.
     */
    static StrippedText stripCompoundMarker(String text) {
        for (var marker : COMPOUND_WORD_MARKERS) {
            if (text.endsWith(marker)) {
                return new StrippedText(text.substring(0, text.length() - marker.length()), true);
            }
        }

        return new StrippedText(text, false);
    }

    record Syllable(Song.Script script, String text, Syllabic syllabic, boolean compound,
            Melisma melisma) implements Lyric {

        public Syllable {
            text = StringUtils.processText(text, ShortA.STRIP);

            if (text.isBlank()) {
                throw new IllegalArgumentException("syllable requires non-blank text");
            }

            if (compound && !syllabicContinues(syllabic)) {
                throw new IllegalArgumentException(
                    "compound syllable requires syllabic BEGIN or MIDDLE, got " + syllabic);
            }
        }

        @Override
        public Extend extend() {
            return switch (melisma) {
                case STARTS -> Extend.START;
                case NONE -> Extend.NONE;
            };
        }

        public Syllable withMelisma(Melisma melisma) {
            return this.melisma == melisma ? this : new Syllable(script, text, syllabic, compound, melisma);
        }

        public enum Melisma {
            NONE, STARTS;

            /**
             * {@code extend} is not a carrier extend.
             */
            public static Melisma of(Extend extend) {
                return extend == Extend.START ? STARTS : NONE;
            }
        }
    }

    record Carrier(Song.Script script, End end) implements Lyric {

        @Override
        public Extend extend() {
            return switch (end) {
                case STOPS -> Extend.STOP;
                case CONTINUES -> Extend.CONTINUE;
            };
        }

        public Carrier withEnd(End end) {
            return this.end == end ? this : new Carrier(script, end);
        }

        public enum End {
            CONTINUES, STOPS;

            /**
             * {@code extend} is a carrier extend.
             */
            public static End of(Extend extend) {
                return extend == Extend.STOP ? STOPS : CONTINUES;
            }
        }
    }

    record StrippedText(String text, boolean hadMarker) {}

    /**
     * The MusicXML {@code <extend>} value of a lyric.
     */
    enum Extend { NONE, START, STOP, CONTINUE }

    enum Syllabic { SINGLE, BEGIN, MIDDLE, END }
}
