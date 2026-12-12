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

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * {@link BeatChange#applyTo}: after "{@code duration} = {@code beat}", the length that
 * {@code duration} had lasts as long as {@code beat} does.
 */
class BeatChangeTest extends UnitTest {

    private static final double ARITHMETIC_TOLERANCE = 1e-9;

    private static final int DOTTED_CROTCHET_BPM = 80;

    /** A dotted crotchet lasts as long as a crotchet at the speed the old crotchet beat gave it. */
    private static final double EXPECTED_QUARTER_NOTES_PER_MINUTE = DOTTED_CROTCHET_BPM;

    private static final QuarterNotesPerMinute SPEED_BEFORE = Tempo.DEFAULT.quarterNotesPerMinute();

    /** Every duration against every beat. */
    static Stream<BeatChange> everyBeatChange() {
        return Stream.of(BeatUnit.values())
            .flatMap(duration -> Stream.of(BeatUnit.values()).map(beat -> new BeatChange(duration, beat)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyBeatChange")
    void testTheOldDurationLastsAsLongAsTheNewBeat(BeatChange beatChange) {
        var speedAfter = beatChange.applyTo(SPEED_BEFORE);

        // Time is ticks / speed: the same time for the old duration at the old speed and the new
        // beat at the new speed.
        var secondsOfOldDuration = beatChange.duration().ticks() / SPEED_BEFORE.value();
        var secondsOfNewBeat = beatChange.beat().ticks() / speedAfter.value();

        assertThat(secondsOfNewBeat).isCloseTo(secondsOfOldDuration, within(ARITHMETIC_TOLERANCE));
    }

    @Test
    void testDottedCrotchetEqualsCrotchetAtEightyBeatsPerMinuteGivesEightyQuarterNotesPerMinute() {
        var dottedCrotchetAtEighty = new Tempo(
            BeatUnit.CROTCHET_DOTTED, new BeatsPerMinute(DOTTED_CROTCHET_BPM), new TempoMarking.Metronome(""));

        var after = new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)
            .applyTo(dottedCrotchetAtEighty.quarterNotesPerMinute());

        assertThat(after.value()).isCloseTo(EXPECTED_QUARTER_NOTES_PER_MINUTE, within(ARITHMETIC_TOLERANCE));
    }
}
