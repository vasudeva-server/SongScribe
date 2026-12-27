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
import songscribe.dom.BeamLevel;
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
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The beam and the stems that {@link LayoutEngine} lays out for a beamed group, and where a stem
 * that is drawn short ends on that beam.
 *
 * <p>Corpus of the flat groups: the beam position LilyPond 2.26 reports ({@code Beam.positions}) for
 * the same notes: the center of the outer beam, in staff spaces, Y up from the middle staff line. A
 * group of equal noteheads gets the same position at any stem spacing, so LilyPond's spacing does
 * not have to match SongScribe's. Unequal beam counts do not change that, because the scorer sizes
 * every stem by the group's largest beam count. The outer edge that a {@link BeamLayout} gives at
 * {@link BeamLevel#EIGHTH} is the outer edge of that beam, Y down.
 */
class BeamLayoutTest extends UnitTest {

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
     * @param slopeSign  the sign of the Y of the beam at the last stem less the Y at the first, Y down:
     *                   -1 when the beam rises to the right
     */
    private record SlopedGroupCase(String description, Supplier<List<NoteElement>> notes, double slopeSign) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * Three notes of one length, the first of them the farthest from the middle line, so that it decides
     * the direction of the stems.
     *
     * @param innermostLevel the innermost level of every note
     */
    private record SlopedTrioCase(BeamLevel innermostLevel, Direction direction) {

        List<NoteElement> notes() {
            return staffPositions().stream().map(this::noteAt).toList();
        }

        private List<Integer> staffPositions() {
            return switch (direction) {
                case UP -> List.of(4, 2, 0);
                case DOWN -> List.of(-4, -2, 0);
            };
        }

        private NoteElement noteAt(int staffPosition) {
            return switch (innermostLevel) {
                case EIGHTH -> quaver(staffPosition, Stem.AUTO);
                case SIXTEENTH -> semiquaver(staffPosition, Stem.AUTO);
                case THIRTY_SECOND -> demiSemiquaver(staffPosition, Stem.AUTO);
            };
        }

        @Override
        public String toString() {
            return "three notes of level %s, stems %s".formatted(innermostLevel, direction);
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

    private static Stream<SlopedTrioCase> slopedTrioCases() {
        return Stream.of(BeamLevel.values())
            .flatMap(level -> Stream.of(Direction.values()).map(direction -> new SlopedTrioCase(level, direction)));
    }

    private static Stream<Named<Supplier<List<NoteElement>>>> everyGroup() {
        var pairs = Stream.concat(
            flatGroupCases().map(testCase -> Named.of(testCase.description(), testCase.notes())),
            slopedGroupCases().map(testCase -> Named.of(testCase.description(), testCase.notes())));
        Stream<Named<Supplier<List<NoteElement>>>> trios =
            slopedTrioCases().map(testCase -> Named.of(testCase.toString(), testCase::notes));

        return Stream.concat(pairs, trios);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flatGroupCases")
    void testAFlatGroupsBeamLineIsTheOuterEdgeOfTheBeamLilyPondEngraves(FlatGroupCase testCase) {
        var group = testCase.notes().get();
        var laidOut = LaidOutGroup.of(group);
        var outward = laidOut.beam().direction().sign();
        var expectedOuterEdgeYDown = -testCase.lilyPondCenterYUp() - outward * BeamMetrics.BEAM_THICKNESS_SS / 2;
        var firstYSs = laidOut.outerEdgeYSs(group.getFirst());

        assertThat(laidOut.outerEdgeYSs(group.getLast())).as("the beam is flat").isEqualTo(firstYSs);
        assertThat(firstYSs)
            .as("the beam's outer edge")
            .isCloseTo(expectedOuterEdgeYDown, within(LilyPondBeamCorpus.TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedGroupCases")
    void testASlopedGroupsBeamFollowsTheNotes(SlopedGroupCase testCase) {
        var group = testCase.notes().get();
        var laidOut = LaidOutGroup.of(group);
        var riseSs = laidOut.outerEdgeYSs(group.getLast()) - laidOut.outerEdgeYSs(group.getFirst());

        assertThat(Math.signum(riseSs)).isEqualTo(testCase.slopeSign());
    }

    /** The middle stem of three passes through every beam but the innermost, and an outer one through none. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedTrioCases")
    void testADrawnStemEndsAtTheCenterOfTheBeamThatItStopsAt(SlopedTrioCase testCase) {
        var group = testCase.notes();
        var laidOut = LaidOutGroup.of(group);
        var beam = laidOut.beam();
        var first = group.getFirst();
        var last = group.getLast();

        assertThat(beam.direction()).as("the direction of the stems").isEqualTo(testCase.direction());
        assertThat(laidOut.outerEdgeYSs(first))
            .as("the beam slopes")
            .isNotCloseTo(laidOut.outerEdgeYSs(last), within(TOLERANCE_SS));

        var towardNoteheads = beam.direction().opposite().ySign();

        for (var note : group) {
            var stem = laidOut.stemOf(note);
            var stemXSs = laidOut.stemCenterXSs(note);
            var level = note == first || note == last ? BeamLevel.EIGHTH : testCase.innermostLevel();
            var centerYSs = (beam.outerEdgeYSs(level, stemXSs) + beam.innerEdgeYSs(level, stemXSs)) / 2;

            assertThat(stem.tipYSs() + towardNoteheads * stem.drawnInsetSs())
                .as("the drawn end of stem %d", group.indexOf(note))
                .isCloseTo(centerYSs, within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyGroup")
    void testEveryStemTipLiesOnTheBeamLine(Supplier<List<NoteElement>> notes) {
        var group = notes.get();
        var laidOut = LaidOutGroup.of(group);

        for (var note : group) {
            assertThat(laidOut.stemOf(note).tipYSs())
                .as("the stem's tip is on the beam")
                .isCloseTo(laidOut.outerEdgeYSs(note), within(TOLERANCE_SS));
        }
    }

    private record LaidOutGroup(LayoutResult result, BeamLayout beam) {

        static LaidOutGroup of(List<NoteElement> notes) {
            var line = beamedSong(notes).getLine(0);
            var beam = line.spanRegistry().findBeamAt(0);
            assertThat(beam).as("the group is beamed").isNotNull();

            var result = LineLayouts.layOut(line);

            return new LaidOutGroup(result, result.requireBeamLayout(beam));
        }

        double stemCenterXSs(NoteElement note) {
            return result.lineColumns().stemCenterXSs(note, beam.direction());
        }

        /** The Y of the outer edge of the beam at the center of the stem of {@code note}. */
        double outerEdgeYSs(NoteElement note) {
            return beam.outerEdgeYSs(BeamLevel.EIGHTH, stemCenterXSs(note));
        }

        LayoutResult.StemLayout stemOf(NoteElement note) {
            var stem = beam.stems().get(note);
            assertThat(stem).as("every member has a stem").isNotNull();

            return stem;
        }
    }
}
