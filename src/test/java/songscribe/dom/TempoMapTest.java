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
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.lines;
import static songscribe.dom.TempoSongs.marks;
import static songscribe.dom.TempoSongs.songOf;
import static songscribe.dom.TempoSongs.tempo;

/**
 * {@link TempoMap}'s contract: what each element's mark makes of the beat and the speed in force,
 * whether it is a barrier, whether it changes the speed, and where the speed first leaves the
 * range.
 *
 * <p>Every song starts at {@link Tempo#DEFAULT}. The marks are {@link TempoSongs}'.
 */
class TempoMapTest extends UnitTest {

    private static final int HALF_SPEED_BPM = 60;
    private static final int SOME_SLOWER_BPM = 100;
    private static final int DOUBLE_SPEED_BPM = 240;

    private static final Tempo SONG_TEMPO = Tempo.DEFAULT;

    /**
     * What is in force at one element.
     *
     * @param beat         the beat the element counts in
     * @param speed        the speed the element plays at
     * @param barrier      whether the element is a barrier
     * @param speedChanges whether the element's speed differs from the speed before it
     */
    private record InForce(BeatUnit beat, QuarterNotesPerMinute speed, boolean barrier, boolean speedChanges) {}

    /**
     * @param description the case, as the test's display name
     * @param lines       the marks of each element of each line, in song order
     * @param expected    what is in force at every element, in song order
     */
    private record InForceCase(String description, List<List<@Nullable Attachment>> lines, List<InForce> expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("inForceCases")
    void testEachMarkSetsWhatIsInForceAtItsElementAndAfterIt(InForceCase testCase) {
        var tempoMap = TempoMap.of(songOf(SONG_TEMPO, testCase.lines()));
        var actual = new ArrayList<InForce>();
        var speedsBefore = new ArrayList<QuarterNotesPerMinute>();

        for (var i = 0; i < testCase.lines().size(); i++) {
            for (var j = 0; j < testCase.lines().get(i).size(); j++) {
                var location = new ElementLocation(i, j);

                actual.add(new InForce(
                    tempoMap.beatAt(location),
                    tempoMap.quarterNotesPerMinuteAt(location),
                    tempoMap.isBarrier(location),
                    tempoMap.speedChangesAt(location)));
                speedsBefore.add(tempoMap.quarterNotesPerMinuteBefore(location));
            }
        }

        var expectedSpeedsBefore = new ArrayList<QuarterNotesPerMinute>();
        expectedSpeedsBefore.add(SONG_TEMPO.quarterNotesPerMinute());
        testCase.expected().stream().map(InForce::speed).forEach(expectedSpeedsBefore::add);
        expectedSpeedsBefore.removeLast();

        assertThat(actual).isEqualTo(testCase.expected());
        assertThat(speedsBefore).as("the speed before each element is the speed after the one before it")
            .isEqualTo(expectedSpeedsBefore);
    }

    static Stream<InForceCase> inForceCases() {
        var songSpeed = SONG_TEMPO.quarterNotesPerMinute();
        var songBeat = SONG_TEMPO.beat();
        var slower = tempo(BeatUnit.QUAVER, SOME_SLOWER_BPM);
        var halved = tempo(songBeat, HALF_SPEED_BPM);
        var newBeatSameSpeed = tempo(BeatUnit.QUAVER, DOUBLE_SPEED_BPM);
        var threeAgainstTwo = new BeatChange(BeatUnit.CROTCHET_DOTTED, songBeat);
        var toMinim = new BeatChange(songBeat, BeatUnit.MINIM);
        var restating = new BeatChange(songBeat, songBeat);
        var unmarked = new InForce(songBeat, songSpeed, false, false);

        return Stream.of(
            new InForceCase("no mark: the song's tempo holds throughout, across a line break",
                lines(marks(NO_MARK, NO_MARK), marks(NO_MARK)),
                List.of(unmarked, unmarked, unmarked)),

            new InForceCase("a tempo change takes effect at its element and holds across a line break",
                lines(marks(NO_MARK, new TempoChangeAttachment(slower)), marks(NO_MARK)),
                List.of(
                    unmarked,
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), true, true),
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), false, false))),

            new InForceCase("a tempo change that restates the beat is no barrier but changes the speed",
                lines(marks(new TempoChangeAttachment(halved))),
                List.of(new InForce(songBeat, halved.quarterNotesPerMinute(), false, true))),

            new InForceCase("a tempo change to a new beat at the same speed is a barrier and changes no speed",
                lines(marks(new TempoChangeAttachment(newBeatSameSpeed))),
                List.of(new InForce(newBeatSameSpeed.beat(), songSpeed, true, false))),

            new InForceCase("a beat change that keeps the beat scales the speed and is no barrier",
                lines(marks(NO_MARK, new BeatChangeAttachment(threeAgainstTwo))),
                List.of(unmarked, new InForce(songBeat, threeAgainstTwo.applyTo(songSpeed), false, true))),

            new InForceCase("a beat change to a new beat scales the speed and is a barrier",
                lines(marks(new BeatChangeAttachment(toMinim))),
                List.of(new InForce(BeatUnit.MINIM, toMinim.applyTo(songSpeed), true, true))),

            new InForceCase("a beat change that restates the beat and the speed is no barrier and changes no speed",
                lines(marks(new BeatChangeAttachment(restating))),
                List.of(unmarked)),

            new InForceCase("a beat change scales the speed that a tempo change set",
                lines(marks(new TempoChangeAttachment(slower), new BeatChangeAttachment(toMinim))),
                List.of(
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), true, true),
                    new InForce(BeatUnit.MINIM, toMinim.applyTo(slower.quarterNotesPerMinute()), true, true)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(BeatUnit.class)
    void testABeatChangeThatRestatesTheSpeedChangesNothingWhateverTheSpeed(BeatUnit beat) {
        var song = songOf(
            tempo(BeatUnit.CROTCHET, SOME_SLOWER_BPM),
            lines(marks(
                beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET),
                beatChange(beat, beat))));
        var tempoMap = TempoMap.of(song);
        var restated = new ElementLocation(0, 1);

        assertThat(tempoMap.speedChangesAt(new ElementLocation(0, 0))).as("the 3:2 change scales the speed").isTrue();
        assertThat(tempoMap.speedChangesAt(restated)).isFalse();
        assertThat(tempoMap.quarterNotesPerMinuteAt(restated))
            .isEqualTo(tempoMap.quarterNotesPerMinuteBefore(restated));
    }

    /**
     * @param description the case, as the test's display name
     * @param lines       the marks of each element of each line, in song order
     * @param expected    the first element whose own mark takes the speed out of range, or
     *                    {@code null} when none does
     */
    private record OutOfRangeCase(
        String description,
        List<List<@Nullable Attachment>> lines,
        @Nullable ElementLocation expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("outOfRangeCases")
    void testTheFirstElementWhoseMarkLeavesTheRangeIsTheFirstInSongOrder(OutOfRangeCase testCase) {
        var tempoMap = TempoMap.of(songOf(SONG_TEMPO, testCase.lines()));

        assertThat(tempoMap.firstOutOfRange()).isEqualTo(testCase.expected());
    }

    static Stream<OutOfRangeCase> outOfRangeCases() {
        var fourTimesFaster = beatChange(BeatUnit.CROTCHET, BeatUnit.SEMI_BREVE);
        var eightTimesSlower = beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER);

        return Stream.of(
            new OutOfRangeCase("every speed in range",
                lines(marks(NO_MARK, fourTimesFaster)), null),
            new OutOfRangeCase("a beat change past the fastest speed",
                lines(marks(fourTimesFaster, fourTimesFaster, NO_MARK)), new ElementLocation(0, 1)),
            new OutOfRangeCase("a beat change past the slowest speed",
                lines(marks(eightTimesSlower, eightTimesSlower)), new ElementLocation(0, 1)),
            new OutOfRangeCase("the first of several offenders, across lines",
                lines(marks(NO_MARK, fourTimesFaster), marks(fourTimesFaster, fourTimesFaster)),
                new ElementLocation(1, 0))
        );
    }
}
