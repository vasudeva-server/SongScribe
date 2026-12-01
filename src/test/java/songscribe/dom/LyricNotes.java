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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Notes that carry a {@link Song.Script#LATIN} lyric, and the lyric read back off a line, for
 * tests that arrange words and melismas.
 */
public final class LyricNotes {

    private LyricNotes() {
    }

    public static SyllableText text(String raw) {
        return Objects.requireNonNull(SyllableText.of(raw));
    }

    public static NoteElement syllable(String text, SyllableEnd end) {
        return withLyric(crotchet(), new Lyric.Syllable(Song.Script.LATIN, text(text), end));
    }

    public static NoteElement carrier(Lyric.Carrier.End end) {
        return withLyric(crotchet(), new Lyric.Carrier(Song.Script.LATIN, end));
    }

    public static NoteElement withLyric(NoteElement note, Lyric lyric) {
        note.putLyric(lyric);

        return note;
    }

    /** {@code null} when the element holds no lyric. */
    public static @Nullable Lyric lyricAt(Line line, int index) {
        return line.getElement(index).getLyricForScript(Song.Script.LATIN);
    }

    /** {@code null} when the element holds no syllable. */
    public static @Nullable SyllableEnd endAt(Line line, int index) {
        return lyricAt(line, index) instanceof Lyric.Syllable syllable ? syllable.end() : null;
    }

    /**
     * The MusicXML syllabic of the syllable at {@code index}, read from the line alone, or
     * {@code null} when the element holds no Latin syllable.
     */
    public static Lyric.@Nullable Syllabic syllabicAt(Line line, int index) {
        return syllabicAt(List.of(line), line, index);
    }

    /**
     * The MusicXML syllabic of the syllable at {@code place}, read through every line of
     * {@code song} in order, or {@code null} when the element holds no Latin syllable.
     */
    public static Lyric.@Nullable Syllabic syllabicAt(Song song, SongPlace place) {
        return syllabicAt(song.getLines(), song.getLine(place.lineIndex()), place.elementIndex());
    }

    /** {@code null} when the element holds no lyric. */
    public static Lyric.@Nullable Extend extendAt(Line line, int index) {
        return switch (lyricAt(line, index)) {
            case null -> null;
            case Lyric.Syllable syllable -> syllable.sustainsMelisma() ? Lyric.Extend.START : Lyric.Extend.NONE;
            case Lyric.Carrier carrier -> carrier.sustainsMelisma() ? Lyric.Extend.CONTINUE : Lyric.Extend.STOP;
        };
    }

    private static Lyric.@Nullable Syllabic syllabicAt(List<Line> lines, Line target, int index) {
        var sequence = new SyllabicSequence();
        Lyric.Syllabic found = null;

        for (var line : lines) {
            var elements = line.getElements();

            for (var elementIndex = 0; elementIndex < elements.size(); elementIndex++) {
                var syllabics = sequence.advance(elements.get(elementIndex));

                //noinspection ObjectEquality
                if (line == target && elementIndex == index) {
                    found = syllabics.get(Song.Script.LATIN);
                }
            }
        }

        return found;
    }
}
