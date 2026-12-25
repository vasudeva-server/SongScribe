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
 * Solves a chain of {@link Spring}s against an available span by weighted water-filling,
 * levelling visual whitespace rather than raw origin-to-origin deltas.
 * <p>
 * The solver is compress-only: a chain that already fits is left at its natural length, which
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
     * @return {@link SpringSolveResult#infeasible()} when the chain overflows with every gap on its
     *         strut; yielding room never makes a chain infeasible. When the chain has no room for all
     *         the yielding room, every gap gives up the same fraction of what its yielding room adds
     *         to its strut
     */
    public static SpringSolveResult solve(List<Spring> springs, double availableSpanSs) {
        var lengthsSs = springs.stream().mapToDouble(Spring::naturalLengthSs).toArray();

        // Fast path: the chain fits, so leave it at rest. Lines are ragged right — the solver
        // never stretches.
        if (sumSs(springs, Spring::naturalLengthSs) <= availableSpanSs) {
            return SpringSolveResult.solved(lengthsSs);
        }

        var strutSumSs = sumSs(springs, Spring::strutSs);
        var floorSumSs = sumSs(springs, Spring::floorWithRoomSs);

        if (availableSpanSs < strutSumSs) {
            return SpringSolveResult.infeasible();
        }

        if (availableSpanSs < floorSumSs) {
            var keptFraction = (availableSpanSs - strutSumSs) / (floorSumSs - strutSumSs);

            return SpringSolveResult.solved(yieldedLengthsSs(springs, keptFraction));
        }

        return compress(springs, lengthsSs, availableSpanSs);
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

    private static double[] yieldedLengthsSs(List<Spring> springs, double keptFraction) {
        return springs.stream()
            .mapToDouble(spring -> {
                var strutSs = spring.strutSs();

                return strutSs + keptFraction * (spring.floorWithRoomSs() - strutSs);
            })
            .toArray();
    }

    /**
     * {@code lengthsSs} enters at natural length and is mutated in place. The span holds every gap at
     * its {@link Spring#floorWithRoomSs}.
     */
    private static SpringSolveResult compress(
        List<Spring> springs,
        double[] lengthsSs,
        double availableSpanSs) {

        var gapCount = springs.size();
        // Natural length per gap, captured before lengthsSs is mutated by clamps below.
        var naturalSs = lengthsSs.clone();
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
        // the final fit — and permanently removes one gap, so the loop is bounded by gapCount passes.
        for (var pass = 0; pass < gapCount; pass++) {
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

                return SpringSolveResult.solved(lengthsSs);
            }

            var worstGap = worst.gap();
            var worstSpring = springs.get(worstGap);
            lengthsSs[worstGap] = worst.atFloor() ? worstSpring.floorWithRoomSs() : naturalSs[worstGap];

            budgetSs -= lengthsSs[worstGap];
            freeWeight -= worstSpring.weight();
            freeOffsetSs -= worstSpring.levelOffsetSs();
            clamped[worstGap] = true;
        }

        // Unreachable, because the span holds every gap at its floor: the last free gap can then hold
        // the remaining budget without breaking its floor, so a pass always settles above. A throw
        // keeps a solver bug from silently mis-spacing the line.
        throw new IllegalStateException(
            "SpringSpacer.solve did not settle within " + gapCount + " passes");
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
