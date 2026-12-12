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

import java.math.BigInteger;
import java.util.Collections;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The speed a {@link Tempo} states, the range that a song's speeds keep to, and the whole beats
 * per minute that a speed gives.
 */
class QuarterNotesPerMinuteTest extends UnitTest {

    private static final int HALF_BEAT_NUMERATOR = 201;
    private static final int HALF_BEAT_DENOMINATOR = 2;
    private static final int ROUNDED_BEAT_NUMERATOR = 200;
    private static final int ROUNDED_BEAT_DENOMINATOR = 3;
    private static final int ROUNDED_BEATS_PER_MINUTE = 67;
    private static final int ROUNDED_HALF_BEATS_PER_MINUTE = 101;
    private static final int WHOLE_BEATS_PER_MINUTE = 100;
    private static final int DOTTED_CROTCHET_BEATS_PER_MINUTE = 80;
    private static final int QUARTER_NOTES_OF_THAT_DOTTED_BEAT = 120;
    private static final int HALVED = 2;

    private static Stream<Tempo> everyTempo() {
        return Stream.of(BeatUnit.values()).flatMap(beat ->
            IntStream.rangeClosed(BeatsPerMinute.MIN, BeatsPerMinute.MAX)
                .mapToObj(beatsPerMinute ->
                    new Tempo(beat, new BeatsPerMinute(beatsPerMinute), new TempoMarking.Metronome(""))));
    }

    private static QuarterNotesPerMinute speedOf(int numerator, int denominator) {
        return new QuarterNotesPerMinute(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    @Test
    void testNoTempoStatesASpeedOutsideTheRangeAndTheEndsOfTheRangeAreReached() {
        var speeds = everyTempo().map(Tempo::quarterNotesPerMinute).toList();

        assertThat(speeds).allMatch(QuarterNotesPerMinute::isInRange);
        assertThat(Collections.min(speeds)).isEqualTo(QuarterNotesPerMinute.MIN);
        assertThat(Collections.max(speeds)).isEqualTo(QuarterNotesPerMinute.MAX);
    }

    @Test
    void testATempoSpeedGivesItsBeatsPerMinuteBackInItsOwnBeat() {
        assertThat(everyTempo()).allSatisfy(tempo ->
            assertThat(tempo.quarterNotesPerMinute().wholeBeatsPerMinute(tempo.beat()))
                .isEqualTo(tempo.beatsPerMinute()));
    }

    /**
     * @param description the case, as the test's display name
     * @param speed       the speed judged
     * @param inRange     whether it is in range
     */
    private record RangeCase(String description, QuarterNotesPerMinute speed, boolean inRange) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("rangeCases")
    void testASpeedIsInRangeFromTheSlowestToTheFastest(RangeCase testCase) {
        assertThat(testCase.speed().isInRange()).isEqualTo(testCase.inRange());
    }

    static Stream<RangeCase> rangeCases() {
        return Stream.of(
            new RangeCase("the slowest speed", QuarterNotesPerMinute.MIN, true),
            new RangeCase("the fastest speed", QuarterNotesPerMinute.MAX, true),
            new RangeCase("half the slowest speed", QuarterNotesPerMinute.MIN.scaledBy(1, HALVED), false),
            new RangeCase("twice the fastest speed", QuarterNotesPerMinute.MAX.scaledBy(HALVED, 1), false));
    }

    /**
     * @param description the case, as the test's display name
     * @param speed       the speed
     * @param beat        the beat the answer counts in
     * @param expected    the whole beats per minute it gives
     */
    private record WholeBeatsCase(
        String description, QuarterNotesPerMinute speed, BeatUnit beat, BeatsPerMinute expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("wholeBeatsCases")
    void testWholeBeatsPerMinuteRoundsToTheNearestNumberAndStaysWithinTheRangeOfATempo(WholeBeatsCase testCase) {
        assertThat(testCase.speed().wholeBeatsPerMinute(testCase.beat())).isEqualTo(testCase.expected());
    }

    static Stream<WholeBeatsCase> wholeBeatsCases() {
        return Stream.of(
            new WholeBeatsCase("a speed that is whole in the beat",
                speedOf(WHOLE_BEATS_PER_MINUTE, 1), BeatUnit.CROTCHET, new BeatsPerMinute(WHOLE_BEATS_PER_MINUTE)),
            new WholeBeatsCase("a speed that is whole in another beat",
                speedOf(QUARTER_NOTES_OF_THAT_DOTTED_BEAT, 1), BeatUnit.CROTCHET_DOTTED,
                new BeatsPerMinute(DOTTED_CROTCHET_BEATS_PER_MINUTE)),
            new WholeBeatsCase("a speed whose nearest whole number is above it",
                speedOf(ROUNDED_BEAT_NUMERATOR, ROUNDED_BEAT_DENOMINATOR), BeatUnit.CROTCHET,
                new BeatsPerMinute(ROUNDED_BEATS_PER_MINUTE)),
            new WholeBeatsCase("a half rounds up",
                speedOf(HALF_BEAT_NUMERATOR, HALF_BEAT_DENOMINATOR), BeatUnit.CROTCHET,
                new BeatsPerMinute(ROUNDED_HALF_BEATS_PER_MINUTE)),
            new WholeBeatsCase("a speed below the range gives the slowest tempo",
                QuarterNotesPerMinute.MIN.scaledBy(1, HALVED), BeatUnit.CROTCHET,
                new BeatsPerMinute(BeatsPerMinute.MIN)),
            new WholeBeatsCase("a speed above the range gives the fastest tempo",
                QuarterNotesPerMinute.MAX.scaledBy(HALVED, 1), BeatUnit.CROTCHET,
                new BeatsPerMinute(BeatsPerMinute.MAX)));
    }

    @Test
    void testTwoSpeedsOfTheSameRatioAreEqual() {
        assertThat(speedOf(WHOLE_BEATS_PER_MINUTE * HALVED, HALVED))
            .isEqualTo(speedOf(WHOLE_BEATS_PER_MINUTE, 1));
    }
}
