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

package songscribe.dom;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.PlayOrder.Repeats;
import songscribe.dom.PlayOrder.Step;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;

/**
 * {@link PlayOrder}: the steps of a song from a start element, and which of them start a passage.
 *
 * <p>A case writes the song in the notation of {@link NotatedSong}, and names each element that is
 * a step.
 */
class PlayOrderTest extends UnitTest {

    /** A repeated section, then a note. An ending over {@link #B_AND_C} splits at its {@code :|}. */
    private static final String SECTION_THEN_C = "|:#open N#a N#b :|#close N#c";

    /** The first bracket holds {@code b}, and the second holds {@code c}. */
    private static final EndingTags B_AND_C = new EndingTags("b", "c");

    /** The names of the first and the last element of an ending, both on one line. */
    private record EndingTags(String first, String last) {}

    /**
     * A song, and the order in which its elements play.
     *
     * @param description the case, as the test's display name
     * @param ending      {@code null} when the song has none
     * @param start       the name of the start element, or {@code null} for
     *                    {@link ElementLocation#SONG_START}
     * @param passages    one string for each passage, in play order: the names of its steps,
     *                    separated by a space
     */
    private record OrderCase(
        String description,
        String notation,
        @Nullable EndingTags ending,
        @Nullable String start,
        Repeats repeats,
        List<String> passages
    ) {

        /** A whole song with no ending. */
        OrderCase(String description, String notation, Repeats repeats, List<String> passages) {
            this(description, notation, null, null, repeats, passages);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orderCases")
    void testTheStepsFollowTheRepeatsAndTheEndings(OrderCase testCase) {
        var notated = NotatedSong.of(testCase.notation());
        var song = notated.song();
        var ending = testCase.ending();
        var start = testCase.start();

        if (ending != null) {
            addEnding(notated, ending);
        }

        var startLocation = start == null ? ElementLocation.SONG_START : notated.at(start);

        assertThat(PlayOrder.from(song, startLocation, testCase.repeats()).steps())
            .containsExactlyElementsOf(stepsOf(notated, testCase.passages()));
    }

    private static void addEnding(NotatedSong notated, EndingTags ending) {
        var song = notated.song();
        var first = notated.at(ending.first());
        var range = new ElementRange(first.elementIndex(), notated.at(ending.last()).elementIndex());

        addInEdit(song, () -> endingOver(song.getLine(first.lineIndex()), range));
    }

    private static List<Step> stepsOf(NotatedSong notated, List<String> passages) {
        var steps = new ArrayList<Step>();

        for (var passage : passages) {
            var startsPassage = true;

            for (var tag : passage.split(" ")) {
                steps.add(new Step(notated.at(tag), startsPassage));
                startsPassage = false;
            }
        }

        return steps;
    }

    static Stream<OrderCase> orderCases() {
        return Stream.of(
            new OrderCase("a rest, a grace note and a bar line are steps, and the terminal is not",
                "N#a |#bar R#rest g0#grace N#b F", Repeats.TAKEN,
                List.of("a bar rest grace b")),

            new OrderCase("the start of a song whose first line is empty is its first element",
                "/ N#a N#b", Repeats.TAKEN,
                List.of("a b")),

            new OrderCase("|: A :| B goes back one time, and passes the :| the second time",
                "|:#open N#a :|#close N#b", Repeats.TAKEN,
                List.of("open a", "a close b")),

            new OrderCase("A :| B goes back to the start of the song",
                "N#a :|#close N#b", Repeats.TAKEN,
                List.of("a", "a close b")),

            new OrderCase("|: A :| goes back from a :| that is the terminal, which is not a step",
                "|:#open N#a :|", Repeats.TAKEN,
                List.of("open a", "a")),

            new OrderCase("A :| B :| C passes the second :|, which closes no section",
                "N#a :|#first N#b :|#second N#c", Repeats.TAKEN,
                List.of("a", "a first b second c")),

            new OrderCase("|: A :|: B :| C repeats each section",
                "|:#open N#a :|:#both N#b :|#close N#c", Repeats.TAKEN,
                List.of("open a", "a both b", "b close c")),

            new OrderCase("|: A :|: B :| C with repeats off plays each section one time",
                "|:#open N#a :|:#both N#b :|#close N#c", Repeats.NOT_TAKEN,
                List.of("open a both b close c")),

            new OrderCase("|: A |: B :| C :| D goes back one time for each :|, the inner one to the inner |:",
                "|:#outer N#a |:#inner N#b :|#innerClose N#c :|#outerClose N#d", Repeats.TAKEN,
                List.of("outer a inner b", "b innerClose c", "a inner b innerClose c outerClose d")),

            new OrderCase("a :| goes back to an earlier line, and a line break starts no passage",
                "|:#open N#a / N#b :|#close N#c", Repeats.TAKEN,
                List.of("open a b", "a b close c")),

            new OrderCase("|: A B :| C with repeats off plays the section one time",
                SECTION_THEN_C, Repeats.NOT_TAKEN,
                List.of("open a b close c")),

            new OrderCase("the first ending is skipped the second time",
                SECTION_THEN_C, B_AND_C, null, Repeats.TAKEN,
                List.of("open a b", "a", "c")),

            new OrderCase("with repeats off, the first ending is skipped",
                SECTION_THEN_C, B_AND_C, null, Repeats.NOT_TAKEN,
                List.of("open a", "c")),

            new OrderCase("a start inside a section still goes back to the start of the section",
                SECTION_THEN_C, null, "b", Repeats.TAKEN,
                List.of("b", "a b close c")),

            new OrderCase("a start inside a first ending plays it, then skips it the second time",
                SECTION_THEN_C, B_AND_C, "b", Repeats.TAKEN,
                List.of("b", "a", "c")),

            new OrderCase("with repeats off, a start inside a first ending goes to the second",
                SECTION_THEN_C, B_AND_C, "b", Repeats.NOT_TAKEN,
                List.of("c"))
        );
    }
}
