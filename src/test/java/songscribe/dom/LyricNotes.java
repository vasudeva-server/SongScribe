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

import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Notes that carry a {@link Song.Script#LATIN} lyric, and the lyric read back off a line, for
 * tests that arrange words and melismas.
 */
public final class LyricNotes {

    private LyricNotes() {
    }

    public static NoteElement syllable(String text, Lyric.Syllabic syllabic) {
        return syllable(text, syllabic, Lyric.Extend.NONE);
    }

    /** @param extend {@link Lyric.Extend#START} opens a melisma; any other value opens none */
    public static NoteElement syllable(String text, Lyric.Syllabic syllabic, Lyric.Extend extend) {
        return withLyric(crotchet(),
            new Lyric.Syllable(Song.Script.LATIN, text, syllabic, false, Lyric.Syllable.Melisma.of(extend)));
    }

    /** @param extend {@link Lyric.Extend#STOP} or {@link Lyric.Extend#CONTINUE} */
    public static NoteElement carrier(Lyric.Extend extend) {
        return withLyric(crotchet(), new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.End.of(extend)));
    }

    public static NoteElement withLyric(NoteElement note, Lyric lyric) {
        note.putLyric(lyric);

        return note;
    }

    /** {@code null} when the element holds no syllable. */
    public static Lyric.@Nullable Syllabic syllabicAt(Line line, int index) {
        var lyric = line.getElement(index).getLyricForScript(Song.Script.LATIN);

        return lyric instanceof Lyric.Syllable syllable ? syllable.syllabic() : null;
    }

    /** {@code null} when the element holds no lyric. */
    public static Lyric.@Nullable Extend extendAt(Line line, int index) {
        var lyric = line.getElement(index).getLyricForScript(Song.Script.LATIN);

        return lyric != null ? lyric.extend() : null;
    }
}
