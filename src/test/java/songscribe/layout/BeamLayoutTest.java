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
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;
import songscribe.engraving.BeamMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;

/**
 * The beam line and the stems that {@link LayoutEngine} lays out for a beamed group.
 *
 * <p>Corpus of the flat groups: the beam position LilyPond 2.26 reports ({@code Beam.positions}) for
 * the same notes: the center of the outer beam, in staff spaces, Y up from the middle staff line. A
 * group of equal noteheads and equal beam counts gets the same position at any stem spacing, so
 * LilyPond's spacing does not have to match SongScribe's. A {@link LayoutResult.BeamLine} is the
 * outer edge of that beam, Y down.
 */
class BeamLayoutTest extends UnitTest {

    /** LilyPond prints positions to two decimals, and the quant offsets differ from it by hundredths. */
    private static final double LILYPOND_TOLERANCE_SS = 0.02;

    private static final double TOLERANCE_SS = 0.0001;

    private static final Stem FORCED_UP = new Stem.Forced(Direction.UP);

    /**
     * @param notes             the group, in line order; a supplier, because each test lays out its
     *                          own notes
     * @param lilyPondCenterYUp the center of the outer beam that LilyPond engraves, Y up from the
     *                          middle staff line
     */
    private record FlatGroupCase(String description, Supplier<List<NoteElement>> notes, double lilyPondCenterYUp) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param notes      the group, in line order
     * @param slopeSign  the sign of the beam line's Y-down slope: -1 when the beam rises to the right
     */
    private record SlopedGroupCase(String description, Supplier<List<NoteElement>> notes, double slopeSign) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<FlatGroupCase> flatGroupCases() {
        return Stream.of(
            new FlatGroupCase(
                "eighths on the middle line, stems down",
                () -> List.of(quaver(0, Stem.AUTO), quaver(0, Stem.AUTO)),
                -3.0),
            new FlatGroupCase(
                "eighths far below the staff, stems up",
                () -> List.of(quaver(9, Stem.AUTO), quaver(9, Stem.AUTO)),
                0.0),
            new FlatGroupCase(
                "three eighths far below the staff, stems up",
                () -> List.of(quaver(9, Stem.AUTO), quaver(9, Stem.AUTO), quaver(9, Stem.AUTO)),
                0.0),
            new FlatGroupCase(
                "an eighth then a thirty-second on one pitch",
                () -> List.of(quaver(1, Stem.AUTO), demiSemiquaver(1, Stem.AUTO)),
                2.81),
            new FlatGroupCase(
                "sixteenths above the staff, stems forced up",
                () -> List.of(semiquaver(-5, FORCED_UP), semiquaver(-5, FORCED_UP)),
                5.19)
        );
    }

    private static Stream<SlopedGroupCase> slopedGroupCases() {
        return Stream.of(
            new SlopedGroupCase(
                "rising pair, stems up",
                () -> List.of(quaver(2, Stem.AUTO), quaver(1, Stem.AUTO)),
                -1.0),
            new SlopedGroupCase(
                "falling pair, stems down",
                () -> List.of(quaver(-2, Stem.AUTO), quaver(0, Stem.AUTO)),
                1.0)
        );
    }

    private static Stream<Named<Supplier<List<NoteElement>>>> everyGroup() {
        return Stream.concat(
            flatGroupCases().map(testCase -> Named.of(testCase.description(), testCase.notes())),
            slopedGroupCases().map(testCase -> Named.of(testCase.description(), testCase.notes())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flatGroupCases")
    void testAFlatGroupsBeamLineIsTheOuterEdgeOfTheBeamLilyPondEngraves(FlatGroupCase testCase) {
        var laidOut = LaidOutGroup.of(testCase.notes().get());
        var line = laidOut.beam().line();
        var outward = laidOut.beam().direction().sign();
        var expectedOuterEdgeYDown = -testCase.lilyPondCenterYUp() - outward * BeamMetrics.BEAM_THICKNESS_SS / 2;

        assertThat(line.slope()).as("the beam is flat").isEqualTo(0.0);
        assertThat(line.originYSs())
            .as("the beam's outer edge")
            .isCloseTo(expectedOuterEdgeYDown, within(LILYPOND_TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedGroupCases")
    void testASlopedGroupsBeamFollowsTheNotes(SlopedGroupCase testCase) {
        var laidOut = LaidOutGroup.of(testCase.notes().get());

        assertThat(Math.signum(laidOut.beam().line().slope())).isEqualTo(testCase.slopeSign());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyGroup")
    void testEveryStemRunsFromItsNoteheadToTheBeamLine(Supplier<List<NoteElement>> notes) {
        var group = notes.get();
        var laidOut = LaidOutGroup.of(group);
        var beam = laidOut.beam();
        var line = beam.line();

        assertThat(line.originXSs())
            .as("the beam line is measured from the first member's column")
            .isCloseTo(laidOut.result().requireElementColumn(group.getFirst()).getXSs(), within(TOLERANCE_SS));

        for (var note : group) {
            var stem = beam.stems().get(note);
            assertThat(stem).as("every member has a stem").isNotNull();

            var beamYSs = line.yAtSs(laidOut.result().requireElementColumn(note).getXSs());
            var noteheadYSs = note.getStaffPosition().toSs();
            var up = beam.direction() == Direction.UP;

            assertThat(up ? stem.topYSs() : stem.bottomYSs())
                .as("the stem's tip is on the beam")
                .isCloseTo(beamYSs, within(TOLERANCE_SS));
            assertThat(up ? stem.bottomYSs() : stem.topYSs())
                .as("the stem's root is at the notehead")
                .isCloseTo(noteheadYSs, within(TOLERANCE_SS));
        }
    }

    private record LaidOutGroup(LayoutResult result, LayoutResult.BeamLayout beam) {

        static LaidOutGroup of(List<NoteElement> notes) {
            var line = beamedSong(notes).getLine(0);
            var beam = line.spanRegistry().findBeamAt(0);
            assertThat(beam).as("the group is beamed").isNotNull();

            var result = LineLayouts.layOut(line);
            var beamLayout = result.getBeamLayout(beam);
            assertThat(beamLayout).as("the beam is laid out").isNotNull();

            return new LaidOutGroup(result, beamLayout);
        }
    }
}
