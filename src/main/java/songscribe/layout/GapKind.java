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

import songscribe.dom.LineRest;
import songscribe.engraving.EngravingConstants;

/**
 * What kind of gap sits between two adjacent columns, and everything that kind decides: how far
 * the pair rests, how close their ink may come, whether the gap takes lyric lift, and how it
 * compresses.
 */
enum GapKind {

    /** A fixed absolute gap taking no lyric lift; it still compresses. */
    GRACE_TO_HOST,

    /**
     * A barline and the mid-line key signature behind it, one typeset unit: the accidentals
     * stand a fixed padding behind their barline, which is this gap's floor as well as its
     * rest, so the gap is frozen.
     */
    BARLINE_TO_KEY_SIGNATURE,

    /** Internal to one beam group, both notes shorter than an eighth; keeps its reduction as its solver weight. */
    TIGHT_BEAM,

    /** Every other pair: a full line rest, freely compressible, taking its share of the lift. */
    NORMAL;

    /**
     * Ideal gap between a grace note and its host note: independent of the song's line rest and of
     * the line's syllables, and the one gap the lyric lift never widens.
     */
    static final double GRACE_HOST_REST_SS = 2.0;  // 16px

    /**
     * The single minimum gap between adjacent note columns, applied wherever a gap can be squeezed.
     * Measured to the leftmost glyph, so a note shifts right only when its accidental would come
     * closer than this to the previous element. Lyric spacing may require more.
     */
    private static final double MIN_COLUMN_GAP_SS = 1.0;  // 8px

    /**
     * Reducing factor applied to the line rest for a gap internal to a beam group whose two notes
     * are both shorter than an eighth note. A pair touching an eighth note (or longer) packs at
     * the full line rest. Beam groups still widen if lyrics require it.
     */
    private static final double BEAM_GROUP_INTERNAL_REST_FACTOR = 0.8;

    private static final double NORMAL_WEIGHT = 1.0;

    /**
     * A key change's position invariant guarantees a barline or repeat in front of it,
     * so the pair is named by {@code curr} alone.
     */
    static GapKind from(ElementColumn prev, ElementColumn curr) {
        if (prev.isGraceNote()) {
            return GRACE_TO_HOST;
        }

        if (curr.isKeyChange()) {
            return BARLINE_TO_KEY_SIGNATURE;
        }

        if (isTightBeamGap(prev, curr)) {
            return TIGHT_BEAM;
        }

        return NORMAL;
    }

    /** Excludes the left column's ink. */
    double restSs(LineRest lineRest) {
        return switch (this) {
            case GRACE_TO_HOST -> GRACE_HOST_REST_SS;
            case BARLINE_TO_KEY_SIGNATURE -> EngravingConstants.KEY_SIGNATURE_PADDING_SS;
            case TIGHT_BEAM -> BEAM_GROUP_INTERNAL_REST_FACTOR * lineRest.valueSs();
            case NORMAL -> lineRest.valueSs();
        };
    }

    double minimumInkGapSs() {
        return switch (this) {
            case BARLINE_TO_KEY_SIGNATURE -> EngravingConstants.KEY_SIGNATURE_PADDING_SS;
            case GRACE_TO_HOST, TIGHT_BEAM, NORMAL -> MIN_COLUMN_GAP_SS;
        };
    }

    boolean isLiftExempt() {
        return switch (this) {
            case GRACE_TO_HOST, BARLINE_TO_KEY_SIGNATURE -> true;
            case TIGHT_BEAM, NORMAL -> false;
        };
    }

    /** Also the factor the lyric lift scales its share by. */
    double weight() {
        return switch (this) {
            case TIGHT_BEAM -> BEAM_GROUP_INTERNAL_REST_FACTOR;
            case GRACE_TO_HOST, BARLINE_TO_KEY_SIGNATURE, NORMAL -> NORMAL_WEIGHT;
        };
    }

    private static boolean isTightBeamGap(ElementColumn prev, ElementColumn curr) {
        return prev.sharesBeamGroupWith(curr) && bothShorterThanEighth(prev, curr);
    }

    private static boolean bothShorterThanEighth(ElementColumn prev, ElementColumn curr) {
        return prev.getElement().getType().beamCount() > 1
            && curr.getElement().getType().beamCount() > 1;
    }
}
