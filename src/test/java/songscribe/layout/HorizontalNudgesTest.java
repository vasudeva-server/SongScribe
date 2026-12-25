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
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.NoteElement;
import songscribe.dom.SpanFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The gaps of {@link HorizontalNudges} on a run of notes that beams and a tie link: two beams of two
 * notes, with the last note of the first tied to the first note of the second.
 */
class HorizontalNudgesTest extends UnitTest {

    /** Farther than the whole run is wide, so that every nudge crosses its neighbors. */
    private static final double CROSSING_NUDGE_SS = 100.0;

    private record NudgeCase(String description, List<Double> nudgesSs) {}

    static Stream<NudgeCase> nudgeCases() {
        return Stream.of(
            new NudgeCase("every note but the last moved right",
                List.of(CROSSING_NUDGE_SS, CROSSING_NUDGE_SS, CROSSING_NUDGE_SS, 0.0)),
            new NudgeCase("every note but the first moved left",
                List.of(0.0, -CROSSING_NUDGE_SS, -CROSSING_NUDGE_SS, -CROSSING_NUDGE_SS)),
            new NudgeCase("the two tied notes moved past each other",
                List.of(0.0, CROSSING_NUDGE_SS, -CROSSING_NUDGE_SS, 0.0))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nudgeCases")
    void testEveryLinkedNoteStandsAtLeastTheMinimumGapRightOfTheOneBeforeIt(NudgeCase testCase) {
        var notes = IntStream.range(0, testCase.nudgesSs().size())
            .<NoteElement>mapToObj(i -> movedSideways(quaver(0, Stem.AUTO), testCase.nudgesSs().get(i)))
            .toList();
        var song = buildSong(line -> notes.forEach(line::append));
        var line = song.getLine(0);
        SpanFactory.addInEdit(song, () -> SpanFactory.beamOver(line, new ElementRange(0, 1)));
        SpanFactory.addInEdit(song, () -> SpanFactory.beamOver(line, new ElementRange(2, 3)));
        song.withModification(() -> line.addTie(notes.get(1)));

        var result = LineLayouts.layOut(line);

        assertThat(result.tieLayouts()).as("the tie has room").hasSize(1);

        for (var i = 1; i < notes.size(); i++) {
            var previous = result.requireElementColumn(notes.get(i - 1));
            var column = result.requireElementColumn(notes.get(i));

            assertThat(column.getXSs() - previous.getXSs())
                .as("note %d from the note before it", i)
                .isGreaterThanOrEqualTo(
                    HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(previous, column) - TOLERANCE_SS);
        }
    }
}
