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
import java.util.function.ToDoubleFunction;

import org.jspecify.annotations.Nullable;

/**
 * How a chain of {@link Spring}s gives up or takes up length. {@link #solve} fits a chain to an
 * available span by weighted water-filling, levelling visual whitespace rather than raw
 * origin-to-origin deltas.
 * <p>
 * The solve is compress-only: a chain that already fits is left at its natural length, which
 * keeps lines ragged-right and preserves the even lyric lift the builder applied.
 * <p>
 * Every gap participates in the fill; a gap that must not give says so through its strut, or
 * through its yielding room while the chain has that room. The class is lyric-unaware: syllable
 * requirements are already folded into each spring.
 */
public final class SpringSpacer {

    private SpringSpacer() {
    }

    /**
     * @param springs the gaps between adjacent column origins, in left-to-right order
     * @return {@link SpringSolveResult.Infeasible} when the chain overflows with every gap on its
     *         strut; yielding room never makes a chain infeasible. When the chain has no room for all
     *         the yielding room, every gap gives up the same fraction of what its yielding room adds
     *         to its strut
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
     * Gives each gap the yielding room that the chain needs to be {@code distanceSs} long. Changes
     * nothing when the springs already hold {@code distanceSs} at their narrowest with room.
     *
     * @param springs    replaced in place; at least one is not {@link Spring#liftExempt}
     * @param distanceSs from the first column of {@code springs} to the last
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
     * A paired grace note's gap takes no share, because {@link ColumnGap#naturalGraceHostDistanceSs}
     * promises the farthest that the pair stands apart.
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
        var lengthsSs = naturalSs.clone();
        var clamped = new boolean[gapCount];
        var freeWeight = 0.0;
        var freeOffsetSs = 0.0;

        for (var spring : springs) {
            freeWeight += spring.weight();
            freeOffsetSs += spring.levelOffsetSs();
        }

        var budgetSs = availableSpanSs;

        // Each pass levels the still-free gaps to weight_i × U, then clamps the single gap that most
        // violates a bound. Clamping the worst violator is always correct — it sits on that bound in
        // the final fit — and permanently removes one gap. With every gap clamped there is no
        // violator, so the loop ends; no pass count is needed. On that last pass U is infinite or
        // NaN, because no free weight is left, and only code that skips clamped gaps reads it.
        while (true) {
            // The still-free gaps' offsets are consumed off the top of the budget; only the
            // remaining whitespace is levelled by weight.
            var unitLevelSs = (budgetSs - freeOffsetSs) / freeWeight;
            var worst = worstViolator(springs, naturalSs, clamped, unitLevelSs);

            if (worst == null) {
                for (var i = 0; i < gapCount; i++) {
                    if (!clamped[i]) {
                        var spring = springs.get(i);
                        lengthsSs[i] = spring.levelOffsetSs() + spring.weight() * unitLevelSs;
                    }
                }

                return lengthsSs;
            }

            var worstGap = worst.gap();
            var worstSpring = springs.get(worstGap);
            lengthsSs[worstGap] = worst.atFloor() ? worstSpring.floorWithRoomSs() : naturalSs[worstGap];

            budgetSs -= lengthsSs[worstGap];
            freeWeight -= worstSpring.weight();
            freeOffsetSs -= worstSpring.levelOffsetSs();
            clamped[worstGap] = true;
        }
    }

    private record Clamp(int gap, boolean atFloor) {}

    private static @Nullable Clamp worstViolator(
        List<Spring> springs,
        double[] naturalSs,
        boolean[] clamped,
        double unitLevelSs) {

        Clamp worst = null;
        var worstViolationSs = 0.0;

        for (var i = 0; i < springs.size(); i++) {
            if (clamped[i]) {
                continue;
            }

            var spring = springs.get(i);
            var targetSs = spring.levelOffsetSs() + spring.weight() * unitLevelSs;
            var belowFloorSs = spring.floorWithRoomSs() - targetSs;
            var aboveNaturalSs = targetSs - naturalSs[i];

            if (belowFloorSs > worstViolationSs) {
                worstViolationSs = belowFloorSs;
                worst = new Clamp(i, true);
            }

            if (aboveNaturalSs > worstViolationSs) {
                worstViolationSs = aboveNaturalSs;
                worst = new Clamp(i, false);
            }
        }

        return worst;
    }
}
