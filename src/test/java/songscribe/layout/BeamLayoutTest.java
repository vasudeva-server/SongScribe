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

import java.awt.Shape;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.dom.Direction;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StemMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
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
 * every stem by the group's largest beam count. The tip of each stem lies on the outer edge of that
 * beam, Y down.
 */
class BeamLayoutTest extends UnitTest {

    private static final Stem FORCED_UP = new Stem.Forced(Direction.UP);

    /**
     * How far from a long edge of a beam a point is that is just inside or outside it: more than the round
     * pen passes an edge on the slopes of these groups.
     */
    private static final double EDGE_PROBE_SS = 0.01;

    /** How far inside an end and a long edge a point is that only a square corner holds. */
    private static final double CORNER_PROBE_SS = 0.002;

    private static final double LILYPOND_MAX_BEAMLET_PROPORTION = 0.75;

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
                5.19),
            new FlatGroupCase(
                "thirty-seconds just below the middle line, stems up",
                () -> List.of(
                    demiSemiquaver(1, Stem.AUTO), demiSemiquaver(1, Stem.AUTO), demiSemiquaver(1, Stem.AUTO)),
                2.81),
            new FlatGroupCase(
                "thirty-seconds just above the middle line, stems down",
                () -> List.of(
                    demiSemiquaver(-1, Stem.AUTO), demiSemiquaver(-1, Stem.AUTO), demiSemiquaver(-1, Stem.AUTO)),
                -2.81)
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("flatGroupCases")
    void testAFlatGroupsBeamLineIsTheOuterEdgeOfTheBeamLilyPondEngraves(FlatGroupCase testCase) {
        var group = testCase.notes().get();
        var laidOut = LaidOutBeam.of(group);
        var outward = laidOut.beam().direction().sign();
        var expectedOuterEdgeYDown = -testCase.lilyPondCenterYUp() - outward * BeamMetrics.BEAM_THICKNESS_SS / 2;
        var firstYSs = laidOut.stemOf(group.getFirst()).tipYSs();

        assertThat(laidOut.stemOf(group.getLast()).tipYSs()).as("the beam is flat").isEqualTo(firstYSs);
        assertThat(firstYSs)
            .as("the beam's outer edge")
            .isCloseTo(expectedOuterEdgeYDown, within(LilyPondBeamCorpus.TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedGroupCases")
    void testASlopedGroupsBeamFollowsTheNotes(SlopedGroupCase testCase) {
        var group = testCase.notes().get();
        var laidOut = LaidOutBeam.of(group);
        var riseSs = laidOut.stemOf(group.getLast()).tipYSs() - laidOut.stemOf(group.getFirst()).tipYSs();

        assertThat(Math.signum(riseSs)).isEqualTo(testCase.slopeSign());
    }

    /** The middle stem of three passes through every beam but the innermost, and an outer one through none. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedTrioCases")
    void testADrawnStemEndsAtTheCenterOfTheBeamThatItStopsAt(SlopedTrioCase testCase) {
        var group = testCase.notes();
        var laidOut = LaidOutBeam.of(group);
        var beam = laidOut.beam();
        var first = group.getFirst();
        var last = group.getLast();

        assertThat(beam.direction()).as("the direction of the stems").isEqualTo(testCase.direction());
        assertThat(laidOut.stemOf(first).tipYSs())
            .as("the beam slopes")
            .isNotCloseTo(laidOut.stemOf(last).tipYSs(), within(TOLERANCE_SS));

        var insideSs = BeamMetrics.BEAM_THICKNESS_SS / 2 - EDGE_PROBE_SS;
        var outsideSs = BeamMetrics.BEAM_THICKNESS_SS / 2 + EDGE_PROBE_SS;

        for (var note : group) {
            var stem = laidOut.stemOf(note);
            var stemXSs = laidOut.stemCenterXSs(note);
            var drawnEndYSs = stem.tipYSs() + laidOut.towardNoteheadsSs(stem.drawnInsetSs());
            var level = note == first || note == last ? BeamLevel.EIGHTH : testCase.innermostLevel();
            var outline = outlineOfTheBeamAt(level, laidOut);

            for (var side : Direction.values()) {
                assertThat(outline.contains(stemXSs, drawnEndYSs + side.ySign() * insideSs))
                    .as("stem %d: the beam reaches half its thickness %s of the drawn end", group.indexOf(note), side)
                    .isTrue();
                assertThat(outline.contains(stemXSs, drawnEndYSs + side.ySign() * outsideSs))
                    .as("stem %d: the beam reaches further %s of the drawn end", group.indexOf(note), side)
                    .isFalse();
            }
        }
    }

    /** @param laidOut a group whose members all carry {@code level}, so that it has one beam there */
    private static Shape outlineOfTheBeamAt(BeamLevel level, LaidOutBeam laidOut) {
        var runs = laidOut.beam().runs().stream().filter(run -> run.level() == level).toList();

        assertThat(runs).as("the beams at %s", level).hasSize(1);

        return ExpectedBeam.of(runs.getFirst(), laidOut).requireOutline();
    }

    /** Each group has three stems, because two tips are always on one line. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("slopedTrioCases")
    void testEveryStemTipLiesOnTheBeamLine(SlopedTrioCase testCase) {
        LaidOutBeam.of(testCase.notes()).assertEveryStemTipLiesOnTheTipLine();
    }

    /** Whether the beam of a group is horizontal. */
    private enum Slant {
        LEVEL,
        SLOPED
    }

    /**
     * @param notes     the group, in line order
     * @param direction the direction of the stems
     * @param slant     whether the beam slopes
     */
    private record OutlineCase(
        String description, Supplier<List<NoteElement>> notes, Direction direction, Slant slant) {

        @Override
        public String toString() {
            return "%s, stems %s".formatted(description, direction);
        }
    }

    private static Stream<OutlineCase> outlineCases() {
        return Stream.of(Direction.values()).flatMap(direction -> {
            var pitch = direction.isUp() ? 1 : -1;
            var trio = new SlopedTrioCase(BeamLevel.SIXTEENTH, direction).staffPositions();

            return Stream.of(
                new OutlineCase(
                    "three demisemiquavers on one pitch",
                    () -> List.of(
                        demiSemiquaver(pitch, Stem.AUTO),
                        demiSemiquaver(pitch, Stem.AUTO),
                        demiSemiquaver(pitch, Stem.AUTO)),
                    direction,
                    Slant.LEVEL),
                new OutlineCase(
                    "semiquaver, quaver, semiquaver on one pitch",
                    () -> List.of(
                        semiquaver(pitch, Stem.AUTO), quaver(pitch, Stem.AUTO), semiquaver(pitch, Stem.AUTO)),
                    direction,
                    Slant.LEVEL),
                new OutlineCase(
                    "semiquaver, semiquaver, quaver on one pitch",
                    () -> List.of(
                        semiquaver(pitch, Stem.AUTO), semiquaver(pitch, Stem.AUTO), quaver(pitch, Stem.AUTO)),
                    direction,
                    Slant.LEVEL),
                new OutlineCase(
                    "quaver, semiquaver, semiquaver on one pitch",
                    () -> List.of(
                        quaver(pitch, Stem.AUTO), semiquaver(pitch, Stem.AUTO), semiquaver(pitch, Stem.AUTO)),
                    direction,
                    Slant.LEVEL),
                new OutlineCase(
                    "quaver, semiquaver, quaver on one pitch",
                    () -> List.of(
                        quaver(pitch, Stem.AUTO), semiquaver(pitch, Stem.AUTO), quaver(pitch, Stem.AUTO)),
                    direction,
                    Slant.LEVEL),
                new OutlineCase(
                    "semiquaver, quaver, semiquaver on a slope",
                    () -> List.of(
                        semiquaver(trio.getFirst(), Stem.AUTO),
                        quaver(trio.get(1), Stem.AUTO),
                        semiquaver(trio.getLast(), Stem.AUTO)),
                    direction,
                    Slant.SLOPED));
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("outlineCases")
    void testEachBeamIsARoundedOutlineOfItsRunOnTheEdgesOfItsLevel(OutlineCase testCase) {
        var group = testCase.notes().get();
        var laidOut = LaidOutBeam.of(group);
        var beam = laidOut.beam();
        var firstYSs = laidOut.stemOf(group.getFirst()).tipYSs();
        var lastYSs = laidOut.stemOf(group.getLast()).tipYSs();

        assertThat(beam.direction()).as("the direction of the stems").isEqualTo(testCase.direction());

        switch (testCase.slant()) {
            case LEVEL -> assertThat(lastYSs).as("the beam is level").isCloseTo(firstYSs, within(TOLERANCE_SS));
            case SLOPED -> assertThat(lastYSs).as("the beam slopes").isNotCloseTo(firstYSs, within(TOLERANCE_SS));
        }

        var runs = beam.runs();

        assertThat(laidOut.layout().beamsSs()).as("one outline for each run").hasSameSizeAs(runs);

        for (var run : runs) {
            assertOutlineOf(ExpectedBeam.of(run, laidOut));
        }
    }

    private static void assertOutlineOf(ExpectedBeam expected) {
        var outline = expected.requireOutline();
        var span = expected.span();
        var corners = new double[] {span.xSs() + CORNER_PROBE_SS, span.rightXSs() - CORNER_PROBE_SS};
        var stepSs = expected.laidOut().towardNoteheadsSs(CORNER_PROBE_SS);

        for (var xSs : corners) {
            assertThat(outline.contains(xSs, expected.outerYSs(xSs) + stepSs))
                .as("%s: the outer corner at %s is square", expected, xSs).isFalse();
            assertThat(outline.contains(xSs, expected.innerYSs(xSs) - stepSs))
                .as("%s: the inner corner at %s is square", expected, xSs).isFalse();
        }
    }

    /** @return from the left to the right end that the beam of {@code run} must have */
    private static Footprint expectedSpanOf(Beam.MemberRun run, LaidOutBeam laidOut) {
        var halfStemSs = StemMetrics.halfWidthSs();

        return switch (run) {
            case Beam.MemberRun.Shared shared -> Footprint.spanning(
                laidOut.stemCenterXSs(shared.members().getFirst().note()) - halfStemSs,
                laidOut.stemCenterXSs(shared.members().getLast().note()) + halfStemSs);
            case Beam.MemberRun.Stub stub -> {
                var centerXSs = laidOut.stemCenterXSs(stub.member().note());

                yield switch (stub.side()) {
                    case LEFT ->
                        Footprint.spanning(centerXSs - BeamMetrics.STUB_LENGTH_SS, centerXSs + halfStemSs);
                    case RIGHT ->
                        Footprint.spanning(centerXSs - halfStemSs, centerXSs + BeamMetrics.STUB_LENGTH_SS);
                };
            }
        };
    }

    /**
     * {@link BeamMetrics#STUB_LENGTH_SS} stands in for LilyPond's limit on a partial beam only while this
     * holds.
     */
    @Test
    void testLilyPondsLimitOnAPartialBeamHasNoEffectAtTheTightestSpacing() {
        var group = List.of(semiquaver(), quaver(), semiquaver());
        var columns = LaidOutBeam.of(group).result().lineColumns();
        var leastStemDistanceSs = BeamMetrics.STUB_LENGTH_SS / LILYPOND_MAX_BEAMLET_PROPORTION;

        for (var i = 1; i < group.size(); i++) {
            var gap = ColumnGap.isolated(columns.require(group.get(i - 1)), columns.require(group.get(i)));

            assertThat(gap.strutSs())
                .as("the least distance of stem %d from the one before it", i)
                .isGreaterThanOrEqualTo(leastStemDistanceSs);
        }
    }

    /**
     * One beam of a group, where the stems of the group and the constants of {@link BeamMetrics} put it.
     *
     * @param span from the left to the right end
     */
    private record ExpectedBeam(LaidOutBeam laidOut, BeamLevel level, Footprint span) {

        static ExpectedBeam of(Beam.MemberRun run, LaidOutBeam laidOut) {
            return new ExpectedBeam(laidOut, run.level(), expectedSpanOf(run, laidOut));
        }

        double outerYSs(double xSs) {
            var levelsIn = level.number() - BeamLevel.EIGHTH.number();

            return laidOut.tipLineYAtSs(xSs)
                + laidOut.towardNoteheadsSs(levelsIn * BeamMetrics.BEAM_TRANSLATION_SS);
        }

        double innerYSs(double xSs) {
            return outerYSs(xSs) + laidOut.towardNoteheadsSs(BeamMetrics.BEAM_THICKNESS_SS);
        }

        /** Fails unless exactly one outline of the group has the ends and the edges of this beam. */
        Shape requireOutline() {
            var matches = laidOut.layout().beamsSs().stream()
                .filter(outline -> hasTheEndsOf(outline) && hasTheEdgesOf(outline))
                .toList();

            assertThat(matches).as("the outlines with the ends and the edges of the %s", this).hasSize(1);

            return matches.getFirst();
        }

        private boolean hasTheEndsOf(Shape outline) {
            var bounds = outline.getBounds2D();

            return Math.abs(bounds.getMinX() - span.xSs()) <= TOLERANCE_SS
                && Math.abs(bounds.getMaxX() - span.rightXSs()) <= TOLERANCE_SS;
        }

        /** Tells whether both edges are where they must be, near each end but clear of its round corners. */
        private boolean hasTheEdgesOf(Shape outline) {
            var stepSs = laidOut.towardNoteheadsSs(EDGE_PROBE_SS);

            return DoubleStream
                .of(span.xSs() + BeamMetrics.BEAM_BLOT_DIAMETER_SS, span.rightXSs() - BeamMetrics.BEAM_BLOT_DIAMETER_SS)
                .allMatch(xSs -> outline.contains(xSs, outerYSs(xSs) + stepSs)
                    && !outline.contains(xSs, outerYSs(xSs) - stepSs)
                    && outline.contains(xSs, innerYSs(xSs) - stepSs)
                    && !outline.contains(xSs, innerYSs(xSs) + stepSs));
        }

        @Override
        public String toString() {
            return "%s beam from %s to %s".formatted(level, span.xSs(), span.rightXSs());
        }
    }
}
