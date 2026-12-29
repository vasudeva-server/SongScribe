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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;
import songscribe.engraving.Staff;

/**
 * A horizontal-spacing correction pass that ports three of LilyPond's optical-spacing corrections:
 * small additive nudges to the ideal (uncompressed) gap between adjacent note columns,
 * compensating for stem-direction illusions. The strut (collision floor) is never touched.
 *
 * <p>A narrowing correction has no visible effect on a gap already at its strut; this is expected,
 * not a bug to "fix" by inflating the constants.
 *
 * <p>Grace columns are ordinary columns here: the gap into a grace and the gap out of it to its
 * host are both corrected, though the grace-to-host gap is {@code liftExempt}.
 *
 * <p>Vertical overlap is how far the two columns' vertical spans intersect, and is zero where they
 * are disjoint. The opposite-stem correction and the correction after a barline grow gradually with
 * it, so a change of pitch by one step makes no jump. The same-direction correction is a fixed
 * amount past a threshold.
 *
 * <p>After an unbeamed note with a flag, the stem of the next note does not change the gap, as in
 * LilyPond. A grace note is not such a note here.
 *
 * <p>Unlike in LilyPond, the same-direction correction applies also when the right note has an
 * accidental.
 *
 * <p>A "knee" (a beam that changes stem direction mid-group) has no correction of its own.
 */
public final class OpticalSpacing {

    /** From LilyPond's NoteSpacing.stem-spacing-correction default. */
    private static final double OPPOSITE_STEM_MAX_CORRECTION_SS = 0.5;

    /** From LilyPond's NoteSpacing.same-direction-correction default. */
    private static final double SAME_DIRECTION_MAX_CORRECTION_SS = 0.25;

    /**
     * Vertical overlap (Ss) at which the opposite-stem and downstem-after-barline corrections reach
     * full strength; one value for both.
     */
    private static final double STEM_OVERLAP_SATURATION_SS = 3.5;

    private static final double SAME_DIRECTION_THRESHOLD_SS = 0.5;

    /** From LilyPond's StaffSpacing.stem-spacing-correction default. */
    private static final double DOWNSTEM_BARLINE_MAX_CORRECTION_SS = 0.4;

    private OpticalSpacing() {
    }

    static List<SprungGap> applyCorrections(List<SprungGap> sprungGaps) {
        var corrected = new ArrayList<SprungGap>(sprungGaps.size());

        for (var sprungGap : sprungGaps) {
            var correctionSs = correctionSs(sprungGap.gap());

            corrected.add(correctionSs == 0.0
                ? sprungGap
                : new SprungGap(sprungGap.gap(), sprungGap.spring().withCorrectionSs(correctionSs)));
        }

        return corrected;
    }

    /** What is added to the rest of the gap between two adjacent columns. Negative when the gap narrows. */
    static double correctionSs(ColumnGap gap) {
        return oppositeStemCorrectionSs(gap)
            + sameDirectionCorrectionSs(gap)
            + downstemAfterBarlineCorrectionSs(gap);
    }

    static double verticalOverlapSs(ColumnGap gap) {
        return gap.prev().absoluteBand().overlapSs(gap.curr().absoluteBand());
    }

    /** @return the fraction of a correction's maximum that this overlap earns, from 0 to 1 */
    private static double saturation(double overlapSs) {
        return Math.clamp(overlapSs / STEM_OVERLAP_SATURATION_SS, 0.0, 1.0);
    }

    private static boolean isUnbeamedNoteWithFlag(ElementColumn column) {
        return column.getElement().getType().beamCount() > 0
            && column.beaming() == Beaming.UNBEAMED
            && !column.isGraceNote();
    }

    /** The stem directions of the two columns of a gap. */
    private record StemPair(Direction prev, Direction curr) {}

    /** @return null when the stems of the two columns do not change the gap */
    private static @Nullable StemPair stemsAcross(ColumnGap gap) {
        var prev = gap.prev();

        if (isUnbeamedNoteWithFlag(prev)) {
            return null;
        }

        var prevDirection = prev.stemDirection();
        var currDirection = gap.curr().stemDirection();

        return prevDirection == null || currDirection == null ? null : new StemPair(prevDirection, currDirection);
    }

    static double oppositeStemCorrectionSs(ColumnGap gap) {
        var stems = stemsAcross(gap);

        if (stems == null || stems.prev() == stems.curr()) {
            return 0.0;
        }

        // Opposite-direction stems sharing one beam group form a "knee", which takes no correction.
        if (gap.prev().sharesBeamGroupWith(gap.curr())) {
            return 0.0;
        }

        var overlapSs = verticalOverlapSs(gap);

        if (overlapSs <= 0.0) {
            return 0.0;
        }

        return saturation(overlapSs) * OPPOSITE_STEM_MAX_CORRECTION_SS * stems.prev().sign();
    }

    static double sameDirectionCorrectionSs(ColumnGap gap) {
        var stems = stemsAcross(gap);

        if (stems == null || stems.prev() != stems.curr()) {
            return 0.0;
        }

        var prevPositionSs = gap.prev().getPositionSs();
        var currPositionSs = gap.curr().getPositionSs();
        var deltaSs = Math.abs(currPositionSs - prevPositionSs);

        if (deltaSs <= SAME_DIRECTION_THRESHOLD_SS) {
            return 0.0;
        }

        // Ss is screen-down here: a larger (more positive) staff position is a LOWER pitch.
        var currIsLower = currPositionSs > prevPositionSs;

        return currIsLower ? -SAME_DIRECTION_MAX_CORRECTION_SS : SAME_DIRECTION_MAX_CORRECTION_SS;
    }

    /** Never narrows the gap. It is 0 when the note and its stem stand clear of the staff. */
    static double downstemAfterBarlineCorrectionSs(ColumnGap gap) {
        var curr = gap.curr();

        if (!gap.prev().isBarline() || curr.stemDirection() != Direction.DOWN) {
            return 0.0;
        }

        var staffBand = new VerticalBand(-Staff.STAFF_HALF_SS, Staff.STAFF_HALF_SS);
        var overlapSs = staffBand.overlapSs(curr.absoluteBand());

        if (overlapSs <= 0.0) {
            return 0.0;
        }

        return saturation(overlapSs) * DOWNSTEM_BARLINE_MAX_CORRECTION_SS;
    }
}
