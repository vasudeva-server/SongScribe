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
 * The vertical stroke that marks the musical start of a line of the lyric text, in the lyric row. For
 * a note, it stands left of the lyric of the note, and for a rest, under the rest. The mark asks for no
 * room of its own, but spacing keeps lyric text clear of the rest above it. All values are in
 * staff spaces, in the coordinates of the surface that the mark is painted on; a mark of a
 * {@link LayoutResult} measures each Y from the top of the painted line.
 */
public record LineStartMarkLayout(double centerXSs, double topYSs, double bottomYSs) {

    public static final double THICKNESS_SS = 0.375;

    private static final double GAP_TO_CONTENT_SS = 0.125;

    /**
     * How far left of the left edge of what stands at a note the center of the mark of the note is.
     */
    public static final double CENTER_LEFT_OF_CONTENT_SS = GAP_TO_CONTENT_SS + THICKNESS_SS / 2;

    /**
     * How far left of that edge the mark of a note reaches. A component that shows the mark beside a
     * lyric must have this much room there, or it clips the mark.
     */
    public static final double REACH_LEFT_OF_CONTENT_SS = CENTER_LEFT_OF_CONTENT_SS + THICKNESS_SS / 2;
}
