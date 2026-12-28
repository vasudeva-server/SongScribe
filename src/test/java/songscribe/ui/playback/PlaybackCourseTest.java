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

package songscribe.ui.playback;

import java.util.function.Function;
import java.util.stream.Stream;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Key;
import songscribe.dom.NoteValue;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.midi.MidiSequences;
import songscribe.ui.playback.PlaybackCourse.LeadInToRepeatedSong;
import songscribe.ui.playback.PlaybackCourse.Loop;
import songscribe.ui.playback.PlaybackCourse.Once;
import songscribe.ui.playback.PlaybackCourse.Repeated;
import songscribe.ui.playback.SequencePlayer.Script;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The selection and Loop decide where a playback starts and what it repeats. The script of each course
 * starts where the course does, and plays one time or repeats as the course states.
 */
class PlaybackCourseTest extends UnitTest {

    private static final String FOUR_CROTCHETS = "N N N N";
    private static final String THREE_BARS = "| | |";

    private static final int LATER_INDEX = 1;
    private static final ElementLocation LATER_ELEMENT = new ElementLocation(0, LATER_INDEX);

    /** The crotchets of {@link #FOUR_CROTCHETS} from {@link #LATER_ELEMENT} to the end. */
    private static final int CROTCHETS_FROM_LATER_ELEMENT = 3;

    private record CourseCase(
        String description,
        @Nullable ElementRangeInLine selection,
        Loop loop,
        PlaybackCourse expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CourseCase> courseCases() {
        var line = songOf(FOUR_CROTCHETS).getLine(0);
        var oneElement = ElementRangeInLine.single(line, LATER_INDEX);
        var severalElements = new ElementRangeInLine(line, new ElementRange(LATER_INDEX, LATER_INDEX + 1));

        return Stream.of(
            new CourseCase(
                "nothing selected, Loop on", null, Loop.ON, new Repeated(ElementLocation.SONG_START)),
            new CourseCase(
                "nothing selected, Loop off", null, Loop.OFF, new Once(ElementLocation.SONG_START)),
            new CourseCase(
                "one element selected, Loop on", oneElement, Loop.ON, new LeadInToRepeatedSong(LATER_ELEMENT)),
            new CourseCase(
                "one element selected, Loop off", oneElement, Loop.OFF, new Once(LATER_ELEMENT)),
            new CourseCase(
                "several elements selected, Loop on", severalElements, Loop.ON, new Repeated(LATER_ELEMENT)),
            new CourseCase(
                "several elements selected, Loop off", severalElements, Loop.OFF, new Once(LATER_ELEMENT)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("courseCases")
    void testTheSelectionAndLoopDecideTheCourse(CourseCase testCase) {
        assertThat(PlaybackCourse.of(testCase.selection(), testCase.loop())).isEqualTo(testCase.expected());
    }

    /**
     * @param course starts at {@link #LATER_ELEMENT}
     * @param expected the script that is expected for the sequence that the course built
     */
    private record ScriptCase(
        String description,
        String notation,
        PlaybackCourse course,
        Function<Sequence, Script> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ScriptCase> scriptCases() {
        var leadInTicks = CROTCHETS_FROM_LATER_ELEMENT * NoteValue.QUARTER.ticks();

        return Stream.of(
            new ScriptCase("once", FOUR_CROTCHETS, new Once(LATER_ELEMENT), Script.Once::new),
            new ScriptCase(
                "repeated",
                FOUR_CROTCHETS,
                new Repeated(LATER_ELEMENT),
                sequence -> new Script.Endless(sequence, 0)),
            new ScriptCase(
                "lead-in to the repeated song",
                FOUR_CROTCHETS,
                new LeadInToRepeatedSong(LATER_ELEMENT),
                sequence -> new Script.Endless(sequence, leadInTicks)),
            new ScriptCase(
                "repeated, in a song that takes no time",
                THREE_BARS,
                new Repeated(LATER_ELEMENT),
                Script.Once::new),
            new ScriptCase(
                "lead-in to the repeated song, in a song that takes no time",
                THREE_BARS,
                new LeadInToRepeatedSong(LATER_ELEMENT),
                Script.Once::new));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scriptCases")
    void testTheScriptStartsAtTheCourseAndRepeatsOnlyWhatTakesTime(ScriptCase testCase)
        throws InvalidMidiDataException {
        var script = testCase.course().script(songOf(testCase.notation()), MidiSequences.PLAIN_PLAYBACK);
        var sequence = script.sequence();

        assertThat(script).isEqualTo(testCase.expected().apply(sequence));
        assertThat(MidiSequences.marks(sequence).getFirst().location())
            .as("the first element that the sequence reaches")
            .isEqualTo(LATER_ELEMENT);
    }

    private static Song songOf(String notation) {
        return SongFactory.compactSong(Key.NO_ACCIDENTALS, notation);
    }
}
