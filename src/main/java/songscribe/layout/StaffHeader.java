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

import java.util.List;

import songscribe.dom.Key;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * The header a staff line opens with: the treble clef and the key signature. Every X is in the
 * staff-space coordinates of the line, from its left edge.
 *
 * <p>The header is not an element of the line: it takes part in no spacing and contributes nothing
 * to the staff's bounds.
 *
 * @param key the key that the signature shows. {@link Key#NO_ACCIDENTALS} leaves a bare clef.
 */
public record StaffHeader(Key key) {

    private static final double CLEF_X_SS = 0.625;

    /**
     * Gap from the clef's right edge to the key signature's left edge, from LilyPond's
     * {@code space-alist}.
     */
    private static final double CLEF_GAP_SS = 0.82;

    /**
     * Gap from the key signature's right edge to the first column's leftmost ink, its
     * accidentals included, from LilyPond's {@code space-alist}. Line spacing neither compresses
     * nor stretches it.
     */
    private static final double KEY_SIGNATURE_FIRST_NOTE_GAP_SS = 2.5;

    /**
     * Span from the clef's <em>left</em> edge to the first column's leftmost ink, its accidentals
     * included, when no key signature intervenes, from LilyPond's {@code space-alist}. A floor on
     * the whole span, not a gap added past the clef.
     */
    private static final double CLEF_FIRST_NOTE_SPAN_SS = 5.0;

    /**
     * Least space from the header's right edge to the first syllable's left edge. The syllable
     * sits below the staff, so it may hang into the first-note gap as far as this.
     */
    private static final double FIRST_SYLLABLE_CLEARANCE_SS = 0.3;

    public double clefXSs() {
        return CLEF_X_SS;
    }

    public double keySignatureXSs() {
        return CLEF_X_SS + clefWidthSs() + CLEF_GAP_SS;
    }

    private static double clefWidthSs() {
        return SMuFLMetadata.advanceWidthSs(SMuFLGlyph.G_CLEF);
    }

    private boolean drawsNoSignature() {
        return key.signatureWidthSs() == 0;
    }

    public double rightEdgeXSs() {
        return drawsNoSignature() ? CLEF_X_SS + clefWidthSs() : keySignatureXSs() + key.signatureWidthSs();
    }

    /**
     * @return the X of the first column's leftmost ink, its accidentals included, when no syllable
     *         moves the column right
     */
    public double firstInkXSs() {
        return drawsNoSignature()
            ? CLEF_X_SS + Math.max(clefWidthSs(), CLEF_FIRST_NOTE_SPAN_SS)
            : rightEdgeXSs() + KEY_SIGNATURE_FIRST_NOTE_GAP_SS;
    }

    /** The first syllable may start no farther left than this. */
    public double firstSyllableLimitXSs() {
        return rightEdgeXSs() + FIRST_SYLLABLE_CLEARANCE_SS;
    }

    /**
     * The first-note gap ends at the first column's leftmost ink, its accidentals included, so a
     * note with an accidental has the same visible gap as a bare note. A first syllable starts no
     * farther left than {@link #firstSyllableLimitXSs}, and moves the column right only when the gap
     * alone does not give that clearance. So removing an accidental or a syllable never moves the
     * first note right. The "?" of a missing lyric asks for no clearance.
     *
     * @param columns the line's columns from its first one on, never empty; when the first is a paired
     *                grace note, its host is among them
     * @return the X of the first column
     */
    double firstColumnXSs(List<ElementColumn> columns) {
        var firstLyric = LyricPlace.startingAt(columns, 0);
        var inkClearedXSs = firstInkXSs() - columns.getFirst().getLeftExtentSs();
        var syllableClearedXSs = firstSyllableLimitXSs()
            + (firstLyric.isLyricMissing() ? 0 : firstLyric.leftReachSs());

        return Math.max(inkClearedXSs, syllableClearedXSs);
    }

    /**
     * Every X left of the header's right edge is inside. The right edge itself is outside, as it is
     * in the staff-line hit region.
     */
    public boolean containsXSs(double xSs) {
        return xSs < rightEdgeXSs();
    }
}
