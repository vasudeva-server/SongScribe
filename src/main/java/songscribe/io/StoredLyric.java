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
package songscribe.io;

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Lyric;
import songscribe.dom.Syllabic;
import songscribe.dom.SyllableEnd;
import songscribe.dom.SyllableText;
import songscribe.util.StringUtils;

/**
 * How both file formats store a lyric, and the decode of a stored lyric into a {@link Lyric}.
 *
 * <p>A stored lyric is a syllabic, an {@link Extend} value and a text. A syllable stores its
 * syllabic and its text, with a trailing compound-word marker when it joins the next syllable
 * through SongScribe's {@code =}/{@code +} operator, and an {@link Extend#START} when it opens a
 * melisma. A melisma carrier stores only an {@link Extend#STOP} or {@link Extend#CONTINUE}. A
 * word carrier is not stored: the load gives one to each note between two syllables of a word.
 */
public final class StoredLyric {

    /**
     * Compound-word boundary marker: a non-breaking hyphen (U+2011) appended to a syllable's
     * text signals that the syllable joins the next via SongScribe's {@code =}/{@code +}
     * operator.
     */
    private static final String COMPOUND_WORD_MARKER = "‑";

    /** Legacy compound marker (zero-width space, U+200B); still recognized on load. */
    private static final String LEGACY_COMPOUND_WORD_MARKER = "​";

    private static final List<String> COMPOUND_WORD_MARKERS =
        List.of(COMPOUND_WORD_MARKER, LEGACY_COMPOUND_WORD_MARKER);

    private StoredLyric() {}

    /**
     * Reads the stored syllabic of a syllable; the decode calls it only for a syllable, because a
     * stored carrier has no syllabic.
     */
    public interface SyllabicReader<E extends Exception> {

        Syllabic read() throws E;
    }

    /**
     * The MusicXML {@code <extend>} value of a lyric.
     */
    public enum Extend { NONE, START, STOP, CONTINUE }

    /**
     * Decodes a stored lyric.
     *
     * @return the lyric, or null when the stored text has no
     *     {@linkplain StringUtils#hasVisibleText visible text}, so the caller drops
     *     the syllable
     */
    public static <E extends Exception> @Nullable Lyric toLyric(
        Extend extend, String text, SyllabicReader<E> syllabicReader) throws E {
        if (extend == Extend.STOP) {
            return new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END);
        }

        if (extend == Extend.CONTINUE) {
            return new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA);
        }

        var continuesWord = syllabicReader.read().continuesWord();
        var compound = false;

        if (continuesWord) {
            var stripped = stripCompoundMarker(text);
            text = stripped.text();
            compound = stripped.hadMarker();
        }

        var syllableText = SyllableText.from(text);

        if (syllableText == null) {
            return null;
        }

        SyllableEnd end;

        if (continuesWord) {
            end = compound ? SyllableEnd.CONTINUES_COMPOUND : SyllableEnd.CONTINUES;
        } else if (extend == Extend.START) {
            end = SyllableEnd.MELISMA;
        } else {
            end = SyllableEnd.WORD_END;
        }

        return new Lyric.Syllable(syllableText, end);
    }

    public static String storedText(Lyric.Syllable syllable) {
        var text = syllable.text().value();

        return syllable.end().isCompound() ? text + COMPOUND_WORD_MARKER : text;
    }

    /**
     * {@code text} is the stored text of a syllable that continues its word.
     */
    private static StrippedText stripCompoundMarker(String text) {
        for (var marker : COMPOUND_WORD_MARKERS) {
            if (text.endsWith(marker)) {
                return new StrippedText(text.substring(0, text.length() - marker.length()), true);
            }
        }

        return new StrippedText(text, false);
    }

    private record StrippedText(String text, boolean hadMarker) {}
}
