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
 * other.
 */
public final class LyricLift {

    private static final double NO_LIFT_SS = 0.0;

    private LyricLift() {
    }

    /**
     * @param sprungGaps the gaps of one line, in line order
     * @return the same gaps in the same order
     * @invariant no strut changes
     * @invariant a lift-exempt gap is unchanged, and its lyric requirement counts for nothing
     * @invariant each other gap's rest grows by its weight times one lift that the whole line shares,
     *     and is then at least its lyric requirement
     * @invariant the lift is the most by which the lyric requirement of a gap that is not lift-exempt
     *     exceeds its rest, and is never below 0; it has no upper limit. The flag of the column on the left
     *     is not counted, because a stem flip must not change the lift
     */
    static List<SprungGap> applyLyricLift(List<SprungGap> sprungGaps) {
        var liftSs = sprungGaps.stream()
            .filter(sprungGap -> !sprungGap.spring().liftExempt())
            .mapToDouble(SprungGap::lyricShortfallSs)
            .reduce(NO_LIFT_SS, Math::max);
        var lifted = new ArrayList<SprungGap>(sprungGaps.size());

        for (var sprungGap : sprungGaps) {
            var spring = sprungGap.spring();

            if (spring.liftExempt()) {
                lifted.add(sprungGap);
                continue;
            }

            var evenRestSs = spring.restSs() + spring.weight() * liftSs;
            var newRestSs = Math.max(evenRestSs, sprungGap.gap().lyricRequirementSs());

            lifted.add(sprungGap.withSpring(spring.withRestSs(newRestSs)));
        }

        return lifted;
    }
}
