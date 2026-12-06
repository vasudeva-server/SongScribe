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

import org.jspecify.annotations.Nullable;

/**
 * What one note holds in one script: a syllable, or a text-less carrier that says the note is sung
 * on a syllable before it. A note that can bear a syllable and holds neither is missing its lyric.
 */
public sealed interface Lyric permits Lyric.Syllable, Lyric.Carrier {

    Song.Script script();

    /**
     * Whether a melisma runs on past this note.
     */
    boolean sustainsMelisma();

    Lyric withMelismaClosed();

    /**
     * The carrier that each note between this lyric and its word's next syllable holds, or
     * {@code null} when no word continues past this lyric.
     */
    Carrier.@Nullable Kind wordGapKind();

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
        public Carrier.@Nullable Kind wordGapKind() {
            return end.wordGapKind();
        }

        public Syllable withEnd(SyllableEnd end) {
            return this.end == end ? this : new Syllable(script, text, end);
        }
    }

    /**
     * A note sung on the syllable before it, inside that syllable's word or under its melisma.
     */
    record Carrier(Song.Script script, Kind kind) implements Lyric {

        @Override
        public boolean sustainsMelisma() {
            return kind == Kind.MELISMA;
        }

        @Override
        public Lyric withMelismaClosed() {
            return sustainsMelisma() ? withKind(Kind.MELISMA_END) : this;
        }

        @Override
        public @Nullable Kind wordGapKind() {
            return kind.joinsWord() ? kind : null;
        }

        Carrier withKind(Kind kind) {
            return this.kind == kind ? this : new Carrier(script, kind);
        }

        public enum Kind {
            /** The note lies inside a word whose syllables are joined by a hyphen. */
            HYPHEN,
            /** The note lies inside a compound word. */
            COMPOUND,
            /** The melisma runs on past this note. */
            MELISMA,
            /** The melisma ends on this note. */
            MELISMA_END;

            public boolean joinsWord() {
                return switch (this) {
                    case HYPHEN, COMPOUND -> true;
                    case MELISMA, MELISMA_END -> false;
                };
            }

            public boolean isMelisma() {
                return !joinsWord();
            }
        }
    }

}
