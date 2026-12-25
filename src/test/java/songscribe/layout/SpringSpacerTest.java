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
import java.util.Random;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.LineRest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.SpringAssertions.assertSameLengths;

/**
 * A chain of springs keeps its natural lengths when it fits, is compressed to the span by levelling
 * whitespace when it does not, gives up its yielding room before its struts, and takes up the room
 * that a distance asks for.
 */
class SpringSpacerTest extends UnitTest {

    private static final double SPAN_STEP_SS = 0.05;

    /** How far past the natural length of a chain the sweeps of spans and distances go. */
    private static final double PAST_NATURAL_SS = 2.0;

    private static final int RANDOM_CHAIN_COUNT = 1000;
    private static final long RANDOM_SEED = 18L;
    private static final int LONGEST_RANDOM_CHAIN = 8;
    private static final double LARGEST_RANDOM_INK_SS = 3.0;
    private static final double LARGEST_RANDOM_STRUT_SS = 6.0;

    private record ChainCase(String description, List<Spring> springs) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Spring spring(GapKind kind, double leftInkSs) {
        return Spring.of(kind, LineRest.DEFAULT, leftInkSs);
    }

    static Stream<ChainCase> chainCases() {
        return Stream.of(
            new ChainCase("gaps that differ in ink", List.of(
                spring(GapKind.NORMAL, 0.5), spring(GapKind.NORMAL, 1.2), spring(GapKind.NORMAL, 3.0))),
            new ChainCase("gaps that differ in weight", List.of(
                spring(GapKind.NORMAL, 1.0),
                spring(GapKind.TIGHT_BEAM, 1.0),
                spring(GapKind.GRACE_TO_HOST, 0.8).withStrutAtLeastSs(2.3),
                spring(GapKind.NORMAL, 1.0))),
            new ChainCase("struts near the rest", List.of(
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(2.8),
                spring(GapKind.TIGHT_BEAM, 1.0).withStrutAtLeastSs(1.5),
                spring(GapKind.NORMAL, 1.0))),
            new ChainCase("a strut longer than the rest", List.of(
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(7.0),
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(1.5))),
            new ChainCase("yielding room short of and past the rest", List.of(
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(1.5).withYieldingRoomAtLeastSs(2.5),
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(1.5).withYieldingRoomAtLeastSs(4.0),
                spring(GapKind.TIGHT_BEAM, 1.0).withStrutAtLeastSs(1.5))),
            new ChainCase("a frozen gap", List.of(
                spring(GapKind.BARLINE_TO_KEY_SIGNATURE, 0.4).withStrutAtLeastSs(1.4),
                spring(GapKind.NORMAL, 1.0).withStrutAtLeastSs(1.2),
                spring(GapKind.NORMAL, 1.0))),
            new ChainCase("only lift-exempt gaps", List.of(
                spring(GapKind.GRACE_TO_HOST, 0.8).withStrutAtLeastSs(2.3),
                spring(GapKind.BARLINE_TO_KEY_SIGNATURE, 0.4).withStrutAtLeastSs(1.4))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testEverySpanIsSolvedWithinTheBoundsOfEachGap(ChainCase testCase) {
        var springs = testCase.springs();
        var naturalSumSs = SpringSpacer.sumSs(springs, Spring::naturalLengthSs);

        for (var spanSs = 0.0; spanSs <= naturalSumSs + PAST_NATURAL_SS; spanSs += SPAN_STEP_SS) {
            assertSolves(springs, spanSs);
        }

        assertSolves(springs, naturalSumSs);
        assertSolves(springs, SpringSpacer.sumSs(springs, Spring::floorWithRoomSs));
        assertSolves(springs, SpringSpacer.sumSs(springs, Spring::strutSs));
    }

    private static void assertSolves(List<Spring> springs, double spanSs) {
        var result = SpringSpacer.solve(springs, spanSs);
        var strutSumSs = SpringSpacer.sumSs(springs, Spring::strutSs);

        if (spanSs < strutSumSs && SpringSpacer.sumSs(springs, Spring::naturalLengthSs) > spanSs) {
            assertThat(result).as("a span of %s", spanSs).isInstanceOf(SpringSolveResult.Infeasible.class);
            return;
        }

        assertThat(result).as("a span of %s", spanSs).isInstanceOf(SpringSolveResult.Solved.class);
        var lengthsSs = ((SpringSolveResult.Solved) result).gapLengthsSs();

        assertThat(lengthsSs).hasSameSizeAs(springs.toArray());

        if (SpringSpacer.sumSs(springs, Spring::naturalLengthSs) <= spanSs) {
            assertThat(lengthsSs)
                .as("a chain that fits a span of %s", spanSs)
                .containsExactly(springs.stream().mapToDouble(Spring::naturalLengthSs).toArray());
            return;
        }

        var sumSs = 0.0;

        for (var i = 0; i < lengthsSs.length; i++) {
            sumSs += lengthsSs[i];
            assertThat(lengthsSs[i])
                .as("gap %d in a span of %s", i, spanSs)
                .isLessThanOrEqualTo(springs.get(i).naturalLengthSs() + TOLERANCE_SS);
        }

        assertThat(sumSs).as("the chain in a span of %s", spanSs).isCloseTo(spanSs, within(TOLERANCE_SS));

        if (spanSs >= SpringSpacer.sumSs(springs, Spring::floorWithRoomSs)) {
            assertOneLevel(springs, lengthsSs, spanSs);
        } else {
            assertOneFractionKept(springs, lengthsSs, spanSs);
        }
    }

    /** A gap off its floor bounds the level from below, and one off its natural length from above. */
    private static void assertOneLevel(List<Spring> springs, double[] lengthsSs, double spanSs) {
        var lowestLevel = Double.NEGATIVE_INFINITY;
        var highestLevel = Double.POSITIVE_INFINITY;

        for (var i = 0; i < lengthsSs.length; i++) {
            var spring = springs.get(i);
            var floorSs = spring.floorWithRoomSs();
            var level = (lengthsSs[i] - spring.levelOffsetSs()) / spring.weight();

            assertThat(lengthsSs[i])
                .as("gap %d in a span of %s", i, spanSs)
                .isGreaterThanOrEqualTo(floorSs - TOLERANCE_SS);

            if (lengthsSs[i] > floorSs + TOLERANCE_SS) {
                lowestLevel = Math.max(lowestLevel, level);
            }

            if (lengthsSs[i] < spring.naturalLengthSs() - TOLERANCE_SS) {
                highestLevel = Math.min(highestLevel, level);
            }
        }

        assertThat(lowestLevel)
            .as("one level fits every gap in a span of %s", spanSs)
            .isLessThanOrEqualTo(highestLevel + TOLERANCE_SS);
    }

    private static void assertOneFractionKept(List<Spring> springs, double[] lengthsSs, double spanSs) {
        var fractions = new ArrayList<Double>();

        for (var i = 0; i < lengthsSs.length; i++) {
            var spring = springs.get(i);
            var roomSs = spring.floorWithRoomSs() - spring.strutSs();

            if (roomSs > 0) {
                fractions.add((lengthsSs[i] - spring.strutSs()) / roomSs);
            } else {
                assertThat(lengthsSs[i])
                    .as("gap %d, with no yielding room, in a span of %s", i, spanSs)
                    .isCloseTo(spring.strutSs(), within(TOLERANCE_SS));
            }
        }

        assertThat(fractions)
            .as("the fractions kept in a span of %s", spanSs)
            .allSatisfy(fraction -> assertThat(fraction).isCloseTo(fractions.getFirst(), within(TOLERANCE_SS)));
    }

    @Test
    void testASpanThatIsExactlyTheSumOfTheFloorsPutsEveryGapOnItsFloor() {
        var random = new Random(RANDOM_SEED);
        var kinds = GapKind.values();

        for (var chain = 0; chain < RANDOM_CHAIN_COUNT; chain++) {
            var springs = new ArrayList<Spring>();
            var gapCount = 1 + random.nextInt(LONGEST_RANDOM_CHAIN);

            for (var i = 0; i < gapCount; i++) {
                springs.add(spring(kinds[random.nextInt(kinds.length)], random.nextDouble() * LARGEST_RANDOM_INK_SS)
                    .withStrutAtLeastSs(random.nextDouble() * LARGEST_RANDOM_STRUT_SS));
            }

            var result = SpringSpacer.solve(springs, SpringSpacer.sumSs(springs, Spring::floorWithRoomSs));

            assertThat(result).as("chain %d", chain).isInstanceOf(SpringSolveResult.Solved.class);

            var lengthsSs = ((SpringSolveResult.Solved) result).gapLengthsSs();

            for (var i = 0; i < gapCount; i++) {
                assertThat(lengthsSs[i])
                    .as("gap %d of chain %d", i, chain)
                    .isCloseTo(springs.get(i).floorWithRoomSs(), within(TOLERANCE_SS));
            }
        }
    }

    /** The springs of a chain once the yielding room for {@code distanceSs} is raised. */
    private record RaisedChain(double distanceSs, List<Spring> springs) {}

    /** The chain at each distance from 0 to past its natural length. */
    private static Stream<RaisedChain> raisedChains(ChainCase testCase) {
        var springs = testCase.springs();
        var farthestSs = SpringSpacer.sumSs(springs, Spring::naturalLengthSs) + PAST_NATURAL_SS;

        return DoubleStream
            .iterate(0.0, distanceSs -> distanceSs <= farthestSs, distanceSs -> distanceSs + SPAN_STEP_SS)
            .mapToObj(distanceSs -> {
                var raised = new ArrayList<>(springs);
                SpringSpacer.raiseYieldingRoom(raised, distanceSs);

                return new RaisedChain(distanceSs, raised);
            });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testRaisingTheYieldingRoomMakesTheFloorsAddUpToTheDistanceAndKeepsStrutsAndRests(ChainCase testCase) {
        var springs = testCase.springs();
        var floorSumSs = SpringSpacer.sumSs(springs, Spring::floorWithRoomSs);
        var farthestSs = springs.stream().allMatch(Spring::liftExempt)
            ? SpringSpacer.sumSs(springs, Spring::naturalLengthSs)
            : Double.POSITIVE_INFINITY;

        raisedChains(testCase).filter(raised -> raised.distanceSs() > floorSumSs).forEach(raised -> {
            assertThat(SpringSpacer.sumSs(raised.springs(), Spring::floorWithRoomSs))
                .as("the floors for a distance of %s", raised.distanceSs())
                .isCloseTo(Math.min(raised.distanceSs(), farthestSs), within(TOLERANCE_SS));
            assertThat(raised.springs()).extracting(Spring::strutSs)
                .containsExactlyElementsOf(springs.stream().map(Spring::strutSs).toList());
            assertThat(raised.springs()).extracting(Spring::restSs)
                .containsExactlyElementsOf(springs.stream().map(Spring::restSs).toList());
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testRaisingTheYieldingRoomChangesNothingThatAlreadyHoldsTheDistance(ChainCase testCase) {
        var springs = testCase.springs();
        var floorSumSs = SpringSpacer.sumSs(springs, Spring::floorWithRoomSs);
        var naturalSumSs = SpringSpacer.sumSs(springs, Spring::naturalLengthSs);

        raisedChains(testCase).filter(raised -> raised.distanceSs() <= naturalSumSs).forEach(raised -> {
            for (var i = 0; i < springs.size(); i++) {
                var before = springs.get(i);
                var after = raised.springs().get(i);
                var gap = "gap %d for a distance of %s".formatted(i, raised.distanceSs());

                if (raised.distanceSs() <= floorSumSs) {
                    assertSameLengths(after, before, gap);
                }

                assertThat(after.naturalLengthSs())
                    .as("the natural length of %s", gap)
                    .isCloseTo(before.naturalLengthSs(), within(TOLERANCE_SS));
            }
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testALiftExemptGapGetsNoYieldingRoomPastItsNaturalLength(ChainCase testCase) {
        var springs = testCase.springs();

        raisedChains(testCase).forEach(raised -> {
            for (var i = 0; i < springs.size(); i++) {
                var before = springs.get(i);

                if (before.liftExempt()) {
                    assertThat(raised.springs().get(i).floorWithRoomSs())
                        .as("lift-exempt gap %d for a distance of %s", i, raised.distanceSs())
                        .isLessThanOrEqualTo(before.naturalLengthSs() + TOLERANCE_SS);
                }
            }
        });
    }
}
