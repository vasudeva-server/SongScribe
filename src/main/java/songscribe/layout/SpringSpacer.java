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
import java.util.function.ToDoubleFunction;

/**
 * How a chain of {@link Spring}s gives up or takes up length. What is levelled is visual whitespace,
 * not the distance from origin to origin.
 * <p>
 * A solve only compresses: lines are ragged right. A gap that must not give says so through its
 * strut, or through its yielding room while the chain has that room. A syllable's requirement must
 * already be in its spring.
 */
public final class SpringSpacer {

    private SpringSpacer() {
    }

    /**
     * The floor of a gap is its {@link Spring#floorWithRoomSs}.
     *
     * @param springs the gaps between adjacent column origins, in left-to-right order
     * @return {@link SpringSolveResult.Infeasible} when the struts alone are longer than
     *         {@code availableSpanSs}; yielding room never makes a chain infeasible
     * @invariant a chain whose natural lengths fit the span keeps them
     * @invariant a chain that does not fit but can be solved is as long as the span, and no gap is
     *     longer than its natural length
     * @invariant when the span holds every floor, no gap is shorter than its floor
     * @invariant when the span holds every floor, one level {@code U} gives each gap that is between
     *     its two bounds the length {@code levelOffsetSs + weight × U}; a gap on its floor would be
     *     shorter at {@code U}, and a gap on its natural length would be longer
     * @invariant when the span holds every strut but not every floor, each gap keeps the same fraction
     *     of what its floor adds to its strut
     */
    public static SpringSolveResult solve(List<Spring> springs, double availableSpanSs) {
        // Fast path: the chain fits, so leave it at rest. Lines are ragged right — the solver
        // never stretches.
        if (sumSs(springs, Spring::naturalLengthSs) <= availableSpanSs) {
            return new SpringSolveResult.Solved(naturalLengthsSs(springs));
        }

        var strutSumSs = sumSs(springs, Spring::strutSs);
        var floorSumSs = sumSs(springs, Spring::floorWithRoomSs);

        if (availableSpanSs < strutSumSs) {
            return new SpringSolveResult.Infeasible();
        }

        if (availableSpanSs < floorSumSs) {
            var keptFraction = (availableSpanSs - strutSumSs) / (floorSumSs - strutSumSs);

            return new SpringSolveResult.Solved(yieldedLengthsSs(springs, keptFraction));
        }

        return new SpringSolveResult.Solved(compress(springs, availableSpanSs));
    }

    /**
     * The floor of a gap is its {@link Spring#floorWithRoomSs}.
     *
     * @param springs    replaced in place
     * @param distanceSs from the first column of {@code springs} to the last
     * @effects when the floors of the gaps add up to less than {@code distanceSs}, raises yielding room
     *     so that they add up to exactly {@code distanceSs}; when every gap is lift-exempt and the natural
     *     lengths add up to less than {@code distanceSs}, the floors reach the natural lengths and no
     *     more. Nothing changes when the floors already hold the distance
     * @invariant no strut and no rest changes
     * @invariant no natural length changes when the natural lengths already hold {@code distanceSs}
     * @invariant a lift-exempt gap gets no room past its natural length
     */
    static void raiseYieldingRoom(List<Spring> springs, double distanceSs) {
        if (sumSs(springs, Spring::floorWithRoomSs) >= distanceSs) {
            return;
        }

        var naturalSumSs = sumSs(springs, Spring::naturalLengthSs);
        var roomsSs = naturalSumSs > distanceSs
            ? compress(springs, distanceSs)
            : widenedLengthsSs(springs, distanceSs - naturalSumSs);

        for (var i = 0; i < springs.size(); i++) {
            springs.set(i, springs.get(i).withYieldingRoomAtLeastSs(roomsSs[i]));
        }
    }

    /**
     * Compare a sum with a span only when it comes from here: two ways to round the same sum could
     * judge the same chain differently.
     */
    static double sumSs(List<Spring> springs, ToDoubleFunction<? super Spring> lengthSs) {
        var sumSs = 0.0;

        // Not DoubleStream.sum(), which compensates for rounding, so that a sum of longer lengths is
        // never the smaller one.
        for (var spring : springs) {
            sumSs += lengthSs.applyAsDouble(spring);
        }

        return sumSs;
    }

    private static double[] naturalLengthsSs(List<Spring> springs) {
        return springs.stream().mapToDouble(Spring::naturalLengthSs).toArray();
    }

    /**
     * A lift-exempt gap takes no share: a key signature stands a fixed padding behind its barline,
     * and {@link ColumnGap#naturalGraceHostDistanceSs} promises the farthest that a paired grace note
     * and its host stand apart.
     */
    private static double[] widenedLengthsSs(List<Spring> springs, double missingSs) {
        var sharedWeight = springs.stream()
            .filter(spring -> !spring.liftExempt())
            .mapToDouble(Spring::weight)
            .sum();

        return springs.stream()
            .mapToDouble(spring -> {
                var shareSs = spring.liftExempt() ? 0.0 : missingSs * spring.weight() / sharedWeight;

                return spring.naturalLengthSs() + shareSs;
            })
            .toArray();
    }

    private static double[] yieldedLengthsSs(List<Spring> springs, double keptFraction) {
        return springs.stream()
            .mapToDouble(spring -> {
                var strutSs = spring.strutSs();

                return strutSs + keptFraction * (spring.floorWithRoomSs() - strutSs);
            })
            .toArray();
    }

    /**
     * The length of each gap of a chain compressed to {@code availableSpanSs}. The span holds every
     * gap at its {@link Spring#floorWithRoomSs}.
     */
    private static double[] compress(List<Spring> springs, double availableSpanSs) {
        var gapCount = springs.size();
        // Natural length per gap, kept apart from lengthsSs, which the clamps below overwrite.
        var naturalSs = naturalLengthsSs(springs);
        var lengthsSs = new double[gapCount];
        var clamped = new boolean[gapCount];
        var freeWeight = 0.0;
        var freeOffsetSs = 0.0;

        for (var spring : springs) {
            freeWeight += spring.weight();
            freeOffsetSs += spring.levelOffsetSs();
        }

        var budgetSs = availableSpanSs;

        // Each pass levels the still-free gaps to weight_i × U, then clamps gaps that are past a
        // bound. Only those past the side that dominates may be clamped: a gap past the other side
        // can come back inside its bounds once U has moved. A pass with a gap past a bound clamps at
        // least one, so the loop ends. With every gap clamped, U has no meaning, because the free
        // weight is zero or a rounding residue, and only code that skips clamped gaps reads it.
        while (true) {
            // The still-free gaps' offsets are consumed off the top of the budget; only the
            // remaining whitespace is levelled by weight.
            var unitLevelSs = (budgetSs - freeOffsetSs) / freeWeight;
            var violations = violations(springs, naturalSs, clamped, unitLevelSs);

            if (violations.isEmpty()) {
                for (var i = 0; i < gapCount; i++) {
                    if (!clamped[i]) {
                        var spring = springs.get(i);
                        lengthsSs[i] = spring.levelOffsetSs() + spring.weight() * unitLevelSs;
                    }
                }

                return lengthsSs;
            }

            var netCorrectionSs = violations.stream().mapToDouble(Violation::correctionSs).sum();

            for (var violation : violations) {
                // With no net correction, the clamps on the two sides cancel and all of them hold.
                if (netCorrectionSs != 0 && Math.signum(violation.correctionSs()) != Math.signum(netCorrectionSs)) {
                    continue;
                }

                var gap = violation.gap();
                var spring = springs.get(gap);
                lengthsSs[gap] = violation.boundSs();
                budgetSs -= lengthsSs[gap];
                freeWeight -= spring.weight();
                freeOffsetSs -= spring.levelOffsetSs();
                clamped[gap] = true;
            }
        }
    }

    /**
     * A free gap that a level puts past one of its bounds.
     *
     * @param correctionSs what brings the gap back to {@code boundSs}: positive for its floor,
     *                     negative for its natural length
     */
    private record Violation(int gap, double boundSs, double correctionSs) {}

    private static List<Violation> violations(
        List<Spring> springs,
        double[] naturalSs,
        boolean[] clamped,
        double unitLevelSs) {

        var violations = new ArrayList<Violation>();

        for (var i = 0; i < springs.size(); i++) {
            if (clamped[i]) {
                continue;
            }

            var spring = springs.get(i);
            var targetSs = spring.levelOffsetSs() + spring.weight() * unitLevelSs;
            var floorSs = spring.floorWithRoomSs();

            if (targetSs < floorSs) {
                violations.add(new Violation(i, floorSs, floorSs - targetSs));
            } else if (targetSs > naturalSs[i]) {
                violations.add(new Violation(i, naturalSs[i], naturalSs[i] - targetSs));
            }
        }

        return violations;
    }
}
