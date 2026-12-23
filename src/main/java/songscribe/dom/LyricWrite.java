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
 * A write of one script's lyric on one element: an erasure, or a lyric to store.
 */
public sealed interface LyricWrite permits LyricWrite.Erase, LyricWrite.Store {

    /**
     * Text that makes no {@link SyllableText} erases the syllable exactly as an empty string does.
     */
    static LyricWrite syllable(String rawText, SyllableEnd end) {
        var text = SyllableText.from(rawText);
        return text == null ? new Erase() : new Store(new Lyric.Syllable(text, end));
    }

    default ElementWrite<StaffElement> toElementWrite(Script script) {
        return switch (this) {
            case Erase() -> new ElementWrite.RemoveLyric(script);
            case Store(var lyric) -> new ElementWrite.PutLyric(script, lyric);
        };
    }

    /**
     * A write that removes the element's lyric.
     */
    record Erase() implements LyricWrite {}

    /**
     * A write that stores {@code lyric} on the element.
     */
    record Store(Lyric lyric) implements LyricWrite {}
}
