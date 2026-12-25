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

/**
 * Line-level lyric span connector (a hyphen between syllables or a melisma extender line), in
 * staff spaces relative to the line's left edge. A dangling extender has no closing element on its
 * line, and ends at the staff's right margin, or at the left edge of a closing barline or repeat
 * that stands there.
 *
 * @param sourceElementIndex the element whose playing and selected colors the connector takes:
 *                           the element that opened it within its line; for the hyphen of a word
 *                           that enters the line, the line's first element that can bear a
 *                           syllable; {@code null} for a melisma continued from the previous line
 * @param endElementIndex    the element of the line that {@code endXSs} is placed from, or
 *                           {@code null} when the connector ends at the edge of the staff
 */
public record LyricConnectorLayout(
    double startXSs,
    double endXSs,
    Kind kind,
    @Nullable Integer sourceElementIndex,
    @Nullable Integer endElementIndex
) {

    public enum Kind {
        HYPHEN,
        DANGLING_HYPHEN,
        EXTENDER,
        DANGLING_EXTENDER
    }
}
