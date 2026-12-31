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

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.beamOverAll;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;

/**
 * Tests {@link Beam#runs()}.
 */
class BeamRunsTest extends UnitTest {

    /**
     * A run that a group is expected to have. A position is the place of a note in the group's list of
     * notes, grace notes included.
     */
    private sealed interface ExpectedRun {

        record Shared(BeamLevel level, List<Integer> positions) implements ExpectedRun {}

        record Stub(BeamLevel level, int position, Beam.StubSide side) implements ExpectedRun {}
    }

    /**
     * A beamed group and every run that it has.
     *
     * @param description the case, as the test's display name
     * @param notes       makes the notes of the group, all of them under one beam
     * @param expected    the runs, in order
     */
    private record RunsCase(String description, Supplier<List<NoteElement>> notes, List<ExpectedRun> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("runsCases")
    void testRunsAreEveryBeamOfTheGroupOutermostLevelFirstAndLeftToRight(RunsCase testCase) {
        var notes = testCase.notes().get();
        var beam = beamOverAll(notes);

        var runs = beam.runs().stream().map(run -> asExpected(run, notes)).toList();

        assertThat(runs).isEqualTo(testCase.expected());
    }

    @Test
    void testCasesCoverEveryStubSide() {
        var sides = runsCases()
            .flatMap(testCase -> testCase.expected().stream())
            .<Beam.StubSide>mapMulti((run, sink) -> {
                if (run instanceof ExpectedRun.Stub stub) {
                    sink.accept(stub.side());
                }
            })
            .distinct();

        assertThat(sides).containsExactlyInAnyOrder(Beam.StubSide.values());
    }

    private static ExpectedRun asExpected(Beam.MemberRun run, List<NoteElement> notes) {
        return switch (run) {
            case Beam.MemberRun.Shared shared -> new ExpectedRun.Shared(
                shared.level(),
                shared.members().stream().map(member -> notes.indexOf(member.note())).toList());
            case Beam.MemberRun.Stub stub -> new ExpectedRun.Stub(
                stub.level(), notes.indexOf(stub.member().note()), stub.side());
        };
    }

    private static ExpectedRun shared(BeamLevel level, Integer... positions) {
        return new ExpectedRun.Shared(level, List.of(positions));
    }

    private static ExpectedRun rightStub(BeamLevel level, int position) {
        return new ExpectedRun.Stub(level, position, Beam.StubSide.RIGHT);
    }

    private static ExpectedRun leftStub(BeamLevel level, int position) {
        return new ExpectedRun.Stub(level, position, Beam.StubSide.LEFT);
    }

    static Stream<RunsCase> runsCases() {
        return Stream.of(
            new RunsCase("the first member's stub is on the right",
                () -> List.of(semiquaver(), quaver(), quaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 1, 2), rightStub(BeamLevel.SIXTEENTH, 0))),
            new RunsCase("the last member's stub is on the left",
                () -> List.of(quaver(), quaver(), semiquaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 1, 2), leftStub(BeamLevel.SIXTEENTH, 2))),
            new RunsCase("an interior stub is toward the neighbor on the right with more beams",
                () -> List.of(quaver(), demiSemiquaver(), semiquaver()),
                List.of(
                    shared(BeamLevel.EIGHTH, 0, 1, 2),
                    shared(BeamLevel.SIXTEENTH, 1, 2),
                    rightStub(BeamLevel.THIRTY_SECOND, 1))),
            new RunsCase("an interior stub is toward the neighbor on the left with more beams",
                () -> List.of(semiquaver(), demiSemiquaver(), quaver()),
                List.of(
                    shared(BeamLevel.EIGHTH, 0, 1, 2),
                    shared(BeamLevel.SIXTEENTH, 0, 1),
                    leftStub(BeamLevel.THIRTY_SECOND, 1))),
            new RunsCase("an interior stub between neighbors with the same number of beams is on the right",
                () -> List.of(quaver(), semiquaver(), quaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 1, 2), rightStub(BeamLevel.SIXTEENTH, 1))),
            new RunsCase("a member with two partial beams has a stub at each of their levels",
                () -> List.of(quaver(), demiSemiquaver(), quaver()),
                List.of(
                    shared(BeamLevel.EIGHTH, 0, 1, 2),
                    rightStub(BeamLevel.SIXTEENTH, 1),
                    rightStub(BeamLevel.THIRTY_SECOND, 1))),
            new RunsCase("adjacent members that carry a level share its beam",
                () -> List.of(semiquaver(), semiquaver(), quaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 1, 2), shared(BeamLevel.SIXTEENTH, 0, 1))),
            new RunsCase("a group with only the primary beam has one run",
                () -> List.of(quaver(), quaver(), quaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 1, 2))),
            new RunsCase("the stubs of one level are in order from the left",
                () -> List.of(semiquaver(), quaver(), semiquaver()),
                List.of(
                    shared(BeamLevel.EIGHTH, 0, 1, 2),
                    rightStub(BeamLevel.SIXTEENTH, 0),
                    leftStub(BeamLevel.SIXTEENTH, 2))),
            new RunsCase("the shared beams of one level are in order from the left",
                () -> List.of(semiquaver(), semiquaver(), quaver(), semiquaver(), semiquaver()),
                List.of(
                    shared(BeamLevel.EIGHTH, 0, 1, 2, 3, 4),
                    shared(BeamLevel.SIXTEENTH, 0, 1),
                    shared(BeamLevel.SIXTEENTH, 3, 4))),
            new RunsCase("a grace note is in no run and does not separate its neighbors",
                () -> List.of(semiquaver(), graceQuaver(), semiquaver()),
                List.of(shared(BeamLevel.EIGHTH, 0, 2), shared(BeamLevel.SIXTEENTH, 0, 2)))
        );
    }
}
