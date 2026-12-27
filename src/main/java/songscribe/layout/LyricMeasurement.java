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

package songscribe.layout;

import java.awt.Font;

import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.FontKey;

/**
 * How a line's lyrics are measured: the script whose syllables take room, and the lyrics font that
 * measures them.
 */
public record LyricMeasurement(LyricFontMetrics metrics, Script script) {

    public static LyricMeasurement of(Font lyricsFont, Script script) {
        return new LyricMeasurement(LyricFontMetrics.forFont(lyricsFont), script);
    }

    /**
     * @param song its lyrics font at the time of the call measures the lyrics
     */
    public static LyricMeasurement of(Song song, Script script) {
        return of(song.getFonts().getFont(FontKey.LYRICS), script);
    }
}
