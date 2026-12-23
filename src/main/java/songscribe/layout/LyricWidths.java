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

import songscribe.font.TextMeasurement;

/**
 * The horizontal room that lyrics take between syllables and no syllable holds itself.
 *
 * @param spaceWidthSs  the width of a word space in the lyrics font
 * @param hyphenWidthSs the width of the hyphen glyph in the lyrics font
 */
public record LyricWidths(double spaceWidthSs, double hyphenWidthSs) {

    // LilyPond's LyricExtender minimum-length (scm/define-grobs.scm): the extender's total length,
    // measured from the end of the syllable, so a melisma spanning few/close notes still reads as a
    // visible line. Longer melismas are unaffected: the extender is clamped to end no earlier than
    // the terminating note's notehead right edge (see ElementColumn#getNoteheadRightEdgeXSs), never
    // the column's right edge, so a stem, flag, or augmentation dot never shifts where it ends.
    static final double MIN_MELISMA_LENGTH_SS = 1.5;

    private static final double HYPHEN_WIDENING_FACTOR = 1.75;

    static LyricWidths forFont(Font lyricsFont) {
        return new LyricWidths(
            TextMeasurement.textWidthSs(lyricsFont, " ").value(),
            TextMeasurement.textWidthSs(lyricsFont, "-").value());
    }

    /** The room one hyphen takes between two syllables. */
    public double hyphenCellWidthSs() {
        return HYPHEN_WIDENING_FACTOR * hyphenWidthSs;
    }
}
