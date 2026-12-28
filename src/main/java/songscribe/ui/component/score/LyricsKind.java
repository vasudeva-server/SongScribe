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

package songscribe.ui.component.score;

import java.util.function.Function;

import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.font.FontKey;

/** The two lyric text blocks below the staves, in their order from the top. */
enum LyricsKind {

    UNDER(FontKey.LYRICS, Song::getUnderLyrics),

    BANGLA(FontKey.BANGLA, Song::getBanglaLyrics);

    private static final Ss BANGLA_TOP_MARGIN_SS = new Ss(2.0);

    private final FontKey fontKey;

    private final Function<Song, String> songText;

    LyricsKind(FontKey fontKey, Function<Song, String> songText) {
        this.fontKey = fontKey;
        this.songText = songText;
    }

    FontKey fontKey() {
        return fontKey;
    }

    /**
     * @return empty string for none
     */
    String songText(Song song) {
        return songText.apply(song);
    }

    Ss topMargin() {
        return switch (this) {
            case UNDER -> new Ss(0);
            case BANGLA -> BANGLA_TOP_MARGIN_SS;
        };
    }
}
