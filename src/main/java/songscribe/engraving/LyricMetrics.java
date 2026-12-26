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

package songscribe.engraving;

/**
 * Dimensions of the lines that lyrics draw, in staff spaces.
 */
public final class LyricMetrics {

    /**
     * The least length of a melisma's extender, so a melisma over few or close notes still reads as
     * a line. It is the minimum length of LilyPond's
     * {@code LyricExtender} ({@code scm/define-grobs.scm}).
     */
    public static final double MIN_MELISMA_LENGTH_SS = 1.5;

    public static final double EXTENDER_STROKE_SS = 0.1045;

    private LyricMetrics() {
    }
}
