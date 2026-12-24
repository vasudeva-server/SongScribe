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

import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * The header a staff line opens with: the treble clef and the key signature, each at the X the
 * layout placed it. The signature draws the line's {@linkplain Line#getRunningKey() running key}.
 * The header is not an element of the line: it takes part in no spacing and contributes nothing to
 * the staff's bounds.
 *
 * @param key {@link Key#NO_ACCIDENTALS} draws nothing and measures zero in both dimensions
 */
public record StaffHeader(double clefXSs, double keySignatureXSs, Key key) {

    private static final double CLEF_X_SS = 0.625;  // 5px

    /**
     * Gap from the clef's right edge to the key signature's left edge, from LilyPond's
     * {@code space-alist} as the two spans below are.
     */
    private static final double CLEF_GAP_SS = 0.82;

    /**
     * Gap from the key signature's right edge to the first column's leftmost ink, its
     * accidentals included. Line spacing neither compresses nor stretches it.
     */
    private static final double KEY_SIGNATURE_FIRST_NOTE_GAP_SS = 2.5;

    /**
     * Span from the clef's <em>left</em> edge to the first column's leftmost ink, its accidentals
     * included, when no key signature intervenes. A floor on the whole span, not a gap added past
     * the clef.
     */
    private static final double CLEF_FIRST_NOTE_SPAN_SS = 5.0;

    /**
     * Least space from the header's right edge to the first syllable's left edge. The syllable
     * sits below the staff, so it may hang into the first-note gap as far as this.
     */
    private static final double FIRST_SYLLABLE_CLEARANCE_SS = 0.3;

    public static StaffHeader of(Key key) {
        return new StaffHeader(CLEF_X_SS, CLEF_X_SS + clefWidthSs() + CLEF_GAP_SS, key);
    }

    private static double clefWidthSs() {
        return SMuFLMetadata.advanceWidthSs(SMuFLGlyph.G_CLEF);
    }

    /** Whether the header is a bare clef. */
    private boolean drawsNoSignature() {
        return key.signatureWidthSs() == 0;
    }

    public double rightEdgeXSs() {
        return drawsNoSignature() ? clefXSs + clefWidthSs() : keySignatureXSs + key.signatureWidthSs();
    }

    /**
     * Where the first column's leftmost ink stands. The first-note gap starts at a different edge
     * depending on what the note follows, as in LilyPond: a key signature's right edge, or, for a
     * bare clef, the clef's <em>left</em> edge, with a floor on the whole span.
     */
    public double firstInkXSs() {
        return drawsNoSignature()
            ? clefXSs + Math.max(clefWidthSs(), CLEF_FIRST_NOTE_SPAN_SS)
            : rightEdgeXSs() + KEY_SIGNATURE_FIRST_NOTE_GAP_SS;
    }

    /** The first syllable may start no farther left than this. */
    public double firstSyllableLimitXSs() {
        return rightEdgeXSs() + FIRST_SYLLABLE_CLEARANCE_SS;
    }

    /**
     * A point exactly on the header's right edge counts as inside, so this agrees with the
     * staff-line hit region.
     */
    public boolean containsXSs(double xSs) {
        return xSs <= rightEdgeXSs();
    }
}
