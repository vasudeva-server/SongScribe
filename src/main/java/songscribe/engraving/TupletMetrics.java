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
 * Tuplet bracket geometry constants ported from LilyPond, in staff spaces.
 */
public final class TupletMetrics {

    public static final double ARM_EXTENSION_SS = 0.2;

    public static final double BRACKET_ARM_HEIGHT_SS = 0.7;

    /** The tuplet bracket stroke width as a multiple of the LilyPond base thickness. */
    private static final double BRACKET_STROKE_MULTIPLIER = 1.61;

    public static final double BRACKET_STROKE_SS =
        EngravingConstants.LILYPOND_BASE_THICKNESS_SS * BRACKET_STROKE_MULTIPLIER;

    /** How far below the path of the bracket line the ink of an arm ends. */
    public static final double BRACKET_ARM_INK_DEPTH_SS = BRACKET_ARM_HEIGHT_SS + BRACKET_STROKE_SS / 2;

    /**
     * The gap from the worst note tip to the bracket <em>line</em>, from LilyPond's
     * {@code TupletBracket.padding}. The arms hang {@link #BRACKET_ARM_HEIGHT_SS} into this gap;
     * they do not push the line up.
     */
    public static final double BRACKET_PADDING_SS = 1.1;

    /**
     * The space between the number of a bracketed tuplet and each half of its bracket line, measured
     * from the text width of the number, which is wider than its ink.
     */
    public static final double NUMBER_GAP_SS = 0.5;

    public static final double MAX_SLOPE_FACTOR = 0.5;

    /**
     * The least height above the top staff line at which a tuplet bracket treats a note as reaching.
     * LilyPond {@code TupletBracket.staff-padding}.
     */
    public static final double STAFF_PADDING_SS = 0.25;

    private TupletMetrics() {}
}
