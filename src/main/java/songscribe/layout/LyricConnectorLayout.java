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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Song;

/**
 * Line-level lyric span connector (a hyphen between syllables or a melisma extender line), in
 * staff spaces relative to the line's left edge. A dangling extender reaches the end of the line
 * without a closing element and is anchored to the last eligible element, not the line width.
 *
 * @param sourceElementIndex the element whose playing and selected colors the connector takes:
 *                           the element that opened it within its line; for the hyphen of a word
 *                           that enters the line, the line's first element that can bear a
 *                           syllable; {@code null} for a melisma continued from the previous line
 */
public record LyricConnectorLayout(
    double startXSs,
    double endXSs,
    Song.Script script,
    Kind kind,
    @Nullable Integer sourceElementIndex
) {

    public enum Kind {
        HYPHEN,
        DANGLING_HYPHEN,
        EXTENDER,
        DANGLING_EXTENDER
    }
}
