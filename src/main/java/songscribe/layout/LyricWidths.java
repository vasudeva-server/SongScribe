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
import java.util.List;
import java.util.stream.IntStream;

import songscribe.dom.SyllableEnd;
import songscribe.font.TextMeasurement;

/**
 * The horizontal room that lyrics take between syllables and no syllable holds itself.
 *
 * @param spaceWidthSs  the width of a word space in the lyrics font
 * @param hyphenWidthSs the width of the hyphen glyph in the lyrics font
 */
public record LyricWidths(double spaceWidthSs, double hyphenWidthSs) {

    private static final double HYPHEN_WIDENING_FACTOR = 1.75;

    // Non-hyphenated syllables reserve more than the bare space glyph, so consecutive words
    // read as clearly separated rather than crowded.
    private static final double NON_HYPHENATED_GAP_SPACE_WIDTH_MULTIPLIER = 1.5;

    /**
     * @param lyricsFont sized in document pixels
     */
    static LyricWidths forFont(Font lyricsFont) {
        return new LyricWidths(
            TextMeasurement.textWidthSs(lyricsFont, " ").value(),
            TextMeasurement.textWidthSs(lyricsFont, "-").value());
    }

    /**
     * The room one hyphen takes when hyphens are spread over a gap, or when one stands in front of
     * the first syllable of a line.
     */
    public double hyphenCellWidthSs() {
        return HYPHEN_WIDENING_FACTOR * hyphenWidthSs;
    }

    /**
     * @param gap the room between two syllables, which the hyphens of a word are spread over
     * @return the left X of the ink of each hyphen, in the coordinates of {@code gap}
     * @invariant the result holds one hyphen for each whole {@link #hyphenCellWidthSs} of the width
     *     of the gap, and one where the gap is narrower than that
     * @invariant the ink centers of two adjacent hyphens are {@link #hyphenCellWidthSs} apart
     * @invariant the ink centers of the first and the last hyphen are equally far from the ends of
     *     the gap on their side
     */
    public List<Double> spreadHyphenXSs(Footprint gap) {
        var cellWidthSs = hyphenCellWidthSs();
        var count = Math.max(1, (int) Math.floor(gap.widthSs() / cellWidthSs));
        var offsetSs = (gap.widthSs() - count * cellWidthSs) / 2;

        return IntStream.range(0, count)
            .mapToObj(i -> new Footprint(gap.xSs() + offsetSs + i * cellWidthSs, cellWidthSs))
            .map(this::centeredHyphenXSs)
            .toList();
    }

    /**
     * @return the left X of the ink of one hyphen that is centered in {@code gap}
     */
    public double centeredHyphenXSs(Footprint gap) {
        return gap.xSs() + (gap.widthSs() - hyphenWidthSs) / 2;
    }

    /**
     * The least gap between two words. It is wider than a word space, so that consecutive words read
     * as clearly separated.
     */
    double wordGapSs() {
        return NON_HYPHENATED_GAP_SPACE_WIDTH_MULTIPLIER * spaceWidthSs;
    }

    /**
     * The least gap from a syllable to the next one: one hyphen's width when the word continues, and
     * {@link #wordGapSs} otherwise.
     */
    double gapAfterSyllableSs(SyllableEnd end) {
        return end.continuesWord() ? hyphenWidthSs : wordGapSs();
    }
}
