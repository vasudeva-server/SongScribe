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

/**
 * Line-level lyric span connector (a hyphen between syllables or a melisma extender line), in
 * staff spaces relative to the line's left edge.
 * <p>
 * Make one only with {@link #between}, which keeps its width from being negative.
 */
public record LyricConnectorLayout(Footprint extent, Kind kind, AnchorSyllable anchor) {

    public enum Kind {
        /** Hyphens spread from the start to the end: to the next syllable, or off the line. */
        HYPHEN,
        /**
         * One hyphen for a word whose next syllable is not on the line yet, although a note on the
         * line waits for it.
         */
        DANGLING_HYPHEN,
        EXTENDER
    }

    /** The syllable whose colors a connector takes. */
    public sealed interface AnchorSyllable permits OnThisLine, OnEarlierLine {}

    public record OnThisLine(int elementIndex) implements AnchorSyllable {}

    /** The connector enters the line through its left edge. */
    public record OnEarlierLine() implements AnchorSyllable {}

    /** @param endXSs an end left of {@code startXSs} moves onto it */
    static LyricConnectorLayout between(double startXSs, double endXSs, Kind kind, AnchorSyllable anchor) {
        return new LyricConnectorLayout(
            Footprint.spanning(startXSs, Math.max(startXSs, endXSs)), kind, anchor);
    }
}
