/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The speed a {@link Tempo} states, and the range that a song's speeds keep to.
 */
class QuarterNotesPerMinuteTest extends UnitTest {

    private static final double ARITHMETIC_TOLERANCE = 1e-9;

    private static final double SECONDS_PER_MINUTE = 60.0;

    private static final double CHAIN_START_SPEED = 97.0;

    private static final Comparator<QuarterNotesPerMinute> BY_VALUE =
        Comparator.comparingDouble(QuarterNotesPerMinute::value);

    private static Stream<Tempo> everyTempo() {
        return Stream.of(BeatUnit.values()).flatMap(beat ->
            IntStream.rangeClosed(BeatsPerMinute.MIN, BeatsPerMinute.MAX)
                .mapToObj(beatsPerMinute ->
                    new Tempo(beat, new BeatsPerMinute(beatsPerMinute), new TempoMarking.Metronome(""))));
    }

    @Test
    void testNoTempoStatesASpeedOutsideTheRangeAndTheEndsOfTheRangeAreReached() {
        var speeds = everyTempo().map(Tempo::quarterNotesPerMinute).toList();

        assertThat(speeds).allMatch(QuarterNotesPerMinute::isInRange);
        assertThat(speeds.stream().min(BY_VALUE)).contains(QuarterNotesPerMinute.MIN);
        assertThat(speeds.stream().max(BY_VALUE)).contains(QuarterNotesPerMinute.MAX);
    }

    @Test
    void testABeatLastsTheSecondsItsBeatsPerMinuteState() {
        var worstDeviation = everyTempo().mapToDouble(tempo -> {
            var secondsFromBeatsPerMinute = SECONDS_PER_MINUTE / tempo.beatsPerMinute().value();
            var quarterNotesPerBeat = tempo.beat().ticks() / (double) BeatUnit.CROTCHET.ticks();
            var secondsFromSpeed = quarterNotesPerBeat * SECONDS_PER_MINUTE / tempo.quarterNotesPerMinute().value();

            return Math.abs(secondsFromBeatsPerMinute - secondsFromSpeed);
        }).max().orElseThrow();

        assertThat(worstDeviation).isLessThan(ARITHMETIC_TOLERANCE);
    }

    /**
     * @param description the case, as the test's display name
     * @param speed       the speed judged
     * @param inRange     whether it is in range
     */
    private record RangeCase(String description, QuarterNotesPerMinute speed, boolean inRange) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("rangeCases")
    void testASpeedIsInRangeFromTheSlowestToTheFastestAndRoundingErrorDoesNotLeaveIt(RangeCase testCase) {
        assertThat(testCase.speed().isInRange()).isEqualTo(testCase.inRange());
    }

    static Stream<RangeCase> rangeCases() {
        var below = Math.nextDown(QuarterNotesPerMinute.MIN.value());
        var above = Math.nextUp(QuarterNotesPerMinute.MAX.value());

        return Stream.of(
            new RangeCase("the slowest speed", QuarterNotesPerMinute.MIN, true),
            new RangeCase("the fastest speed", QuarterNotesPerMinute.MAX, true),
            new RangeCase("the slowest speed less one unit of rounding error",
                new QuarterNotesPerMinute(below), true),
            new RangeCase("the fastest speed plus one unit of rounding error",
                new QuarterNotesPerMinute(above), true),
            new RangeCase("half the slowest speed",
                new QuarterNotesPerMinute(QuarterNotesPerMinute.MIN.value() / 2), false),
            new RangeCase("twice the fastest speed",
                new QuarterNotesPerMinute(QuarterNotesPerMinute.MAX.value() * 2), false)
        );
    }

    @Test
    void testAChainOfBeatChangesBackToAnEndOfTheRangeStaysInRange() {
        var misses = new ArrayList<String>();

        for (var end : new QuarterNotesPerMinute[] {QuarterNotesPerMinute.MIN, QuarterNotesPerMinute.MAX}) {
            for (var duration : BeatUnit.values()) {
                for (var beat : BeatUnit.values()) {
                    var there = new BeatChange(duration, beat).applyTo(end);
                    var back = new BeatChange(beat, duration).applyTo(there);

                    if (!back.isInRange()) {
                        misses.add(duration + " = " + beat + " from " + end.value());
                    }
                }
            }
        }

        assertThat(misses).isEmpty();
    }

    /**
     * @param description the case, as the test's display name
     * @param first       one speed
     * @param second      the other
     * @param same        whether they are one speed to a musician
     */
    private record SameSpeedCase(
        String description, QuarterNotesPerMinute first, QuarterNotesPerMinute second, boolean same
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("sameSpeedCases")
    void testTwoSpeedsAreOneSpeedWhenTheyDifferByNoMoreThanARoundingErrorWhicheverIsAsked(SameSpeedCase testCase) {
        assertThat(testCase.first().isSameSpeedAs(testCase.second())).isEqualTo(testCase.same());
        assertThat(testCase.second().isSameSpeedAs(testCase.first())).isEqualTo(testCase.same());
    }

    static Stream<SameSpeedCase> sameSpeedCases() {
        var start = new QuarterNotesPerMinute(CHAIN_START_SPEED);
        var beats = BeatUnit.values();
        var chained = start;

        for (var i = 0; i < beats.length; i++) {
            chained = new BeatChange(beats[i], beats[(i + 1) % beats.length]).applyTo(chained);
        }

        return Stream.of(
            new SameSpeedCase("a chain of beat changes that returns to its first speed", start, chained, true),
            new SameSpeedCase("a speed and itself", start, start, true),
            new SameSpeedCase("two speeds that differ",
                start, new QuarterNotesPerMinute(CHAIN_START_SPEED + 1), false)
        );
    }
}
