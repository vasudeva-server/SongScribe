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

/**
 * The lyric lift pass: widens the rest gaps of a line's springs so adjacent syllables clear each
 * other. Struts (collision floors) are untouched, so the solver can still compress the springs.
 */
public final class LyricLift {

    private static final double NO_LYRIC_REQUIREMENT_SS = 0.0;

    private static final double NO_LIFT_SS = 0.0;

    private LyricLift() {
    }

    /**
     * @param sprungGaps the gaps of one line, in line order
     * @return the same gaps in the same order
     * @invariant a lift-exempt gap is unchanged, and its lyric requirement counts for nothing
     * @invariant each other gap's rest grows by its weight times one lift that the whole line shares,
     *     and is then at least its lyric requirement
     * @invariant the lift is the most by which the lyric requirement of a gap that is not lift-exempt
     *     exceeds its rest, the flag of the column on its left not counted, and is never below 0; it has
     *     no upper limit
     */
    static List<SprungGap> applyLyricLift(List<SprungGap> sprungGaps) {

        var requirementsSs = new double[sprungGaps.size()];
        var liftSs = NO_LIFT_SS;

        for (var i = 0; i < sprungGaps.size(); i++) {
            var sprungGap = sprungGaps.get(i);
            var spring = sprungGap.spring();

            // A lift-exempt gap (grace→host, barline→key signature) never lifts: it keeps its fixed
            // rest and imposes no lyric requirement, so it neither spikes nor drives the line-wide
            // even lift.
            if (spring.liftExempt()) {
                requirementsSs[i] = NO_LYRIC_REQUIREMENT_SS;
                continue;
            }

            var gap = sprungGap.gap();
            var requirementSs = gap.lyricRequirementSs();
            requirementsSs[i] = requirementSs;

            // The largest shortfall on the line becomes the even lift; a tight beam gap contributes
            // only its own small shortfall, so it never inflates the whole line.
            //
            // The rest is measured with the flag's contribution backed out first (see
            // ElementColumn#getFlagExtentSs): the requirement is a lyric-clearance need, measured
            // from the notehead, and the flag has no bearing on it. Leaving the flag in would let an
            // unrelated stem flip change which gap "wins" the largest-shortfall vote and so silently
            // change the lift applied to the whole line.
            var restExcludingFlagSs = spring.restSs() - gap.prev().getFlagExtentSs();
            var shortfallSs = requirementSs - restExcludingFlagSs;

            liftSs = Math.max(liftSs, shortfallSs);
        }

        var lifted = new ArrayList<SprungGap>(sprungGaps.size());

        for (var i = 0; i < sprungGaps.size(); i++) {
            var sprungGap = sprungGaps.get(i);
            var spring = sprungGap.spring();

            if (spring.liftExempt()) {
                lifted.add(sprungGap);
                continue;
            }

            var evenRestSs = spring.restSs() + spring.weight() * liftSs;
            var newRestSs = Math.max(evenRestSs, requirementsSs[i]);

            lifted.add(new SprungGap(sprungGap.gap(), spring.withRestSs(newRestSs)));
        }

        return lifted;
    }
}
