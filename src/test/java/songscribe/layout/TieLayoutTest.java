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

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.Stem;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.layout.stacking.NoteAttachedStacker;
import songscribe.shape.AccentShape;
import songscribe.shape.BezierBow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * Where {@link TieLayout} puts the two ends of a tie, how high the tie rises from them, and how the marks
 * of its first note clear it.
 *
 * <p>The seats come from engraving rules: the distance from the notes to the ends, and whether the
 * ends attach at the sides of the noteheads or at their centers.
 */
class TieLayoutTest extends UnitTest {

    /** LilyPond's {@code tip-staff-line-clearance}, 0.45 half staff spaces. */
    private static final double LILYPOND_LINE_CLEARANCE_SS = 0.225;

    /** The seat of a tie from a note in a space next to a staff line, toward that line. */
    private static final double LILYPOND_SPACE_BY_LINE_SEAT_SS = Staff.HALF_SPACE_SS + LILYPOND_LINE_CLEARANCE_SS;

    /** The seat of a tie from a line with its ends outside the staff, 1.5 half staff spaces in LilyPond. */
    private static final double LILYPOND_LINE_SEAT_OUTSIDE_STAFF_SS = 0.75;

    /** The seat of a tie over the dot of a note on a line, when no line is drawn next above the dot. */
    private static final double LILYPOND_DOT_SEAT_SS = 1.0;

    /** The seat of a tie over the dot of a note on a line, when a staff line or a ledger line is next above the dot. */
    private static final double LILYPOND_DOT_BY_LINE_SEAT_SS = 1.225;

    /** From the outer edge of a stem to the end of a tie that faces it, in LilyPond's output. */
    private static final double LILYPOND_STEM_GAP_SS = 0.335;

    /** The painted thickness of a LilyPond tie at its middle, 5/3 staff line thicknesses. */
    private static final double LILYPOND_APEX_THICKNESS_SS = 5.0 / 3.0 * EngravingConstants.LILYPOND_BASE_THICKNESS_SS;

    /** Far enough below the staff that a tie under the notes meets no staff line. */
    private static final StaffPosition FAR_BELOW_STAFF = new StaffPosition(9);

    /** Halves up to this many times the least width: the widest is close to its height limit. */
    private static final int WIDTH_STEPS = 50;

    /** Stacking reserves a tie as chords, and a mark as a flattened outline, which lie this close to the curves. */
    private static final double STACKING_TOLERANCE_SS = 0.02;

    /** A staff too narrow to hold one note past its header. */
    private static final double OVERFULL_LINE_WIDTH_SS = 1.0;

    private static final double FITTING_LINE_WIDTH_SS = 40.0;

    private static final double ENTRY_XSS = 5.0;
    private static final double EXIT_XSS = 30.0;

    /** The stems of the two notes of a tie, in the order of the notes. */
    private enum StemPair {
        BOTH_UP(Direction.UP, Direction.UP),
        BOTH_DOWN(Direction.DOWN, Direction.DOWN),
        UP_THEN_DOWN(Direction.UP, Direction.DOWN),
        DOWN_THEN_UP(Direction.DOWN, Direction.UP);

        private final Stem first;
        private final Stem second;

        StemPair(Direction first, Direction second) {
            this.first = new Stem.Forced(first);
            this.second = new Stem.Forced(second);
        }
    }

    /** Two tied notes at {@code position}. */
    private record TiedPair(StaffPosition position, StemPair stems) {}

    private static Stream<StaffPosition> staffPositions() {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value())
            .mapToObj(StaffPosition::new);
    }

    private static Stream<TiedPair> tiedPairs(Predicate<? super StaffPosition> positions, StemPair... stemPairs) {
        return staffPositions()
            .filter(positions)
            .flatMap(position -> Stream.of(stemPairs).map(stems -> new TiedPair(position, stems)));
    }

    /** The seat of the ends of a tie in the corpus, and where they attach at that seat. */
    private record Seat(double ss, Attachment attachment) {}

    private static final Seat HALF_SPACE_SEAT = new Seat(Staff.HALF_SPACE_SS, Attachment.HEAD_SIDES);
    private static final Seat LINE_SEAT_IN_STAFF = new Seat(LILYPOND_LINE_CLEARANCE_SS, Attachment.HEAD_SIDES);
    private static final Seat SPACE_BY_LINE_SEAT = new Seat(LILYPOND_SPACE_BY_LINE_SEAT_SS, Attachment.HEAD_CENTERS);
    private static final Seat LINE_SEAT_OUTSIDE_STAFF =
        new Seat(LILYPOND_LINE_SEAT_OUTSIDE_STAFF_SS, Attachment.HEAD_CENTERS);
    private static final Seat DOT_SEAT = new Seat(LILYPOND_DOT_SEAT_SS, Attachment.HEAD_CENTERS);
    private static final Seat DOT_BY_LINE_SEAT = new Seat(LILYPOND_DOT_BY_LINE_SEAT_SS, Attachment.HEAD_CENTERS);

    /** @param dots the dots of the first note */
    private record SeatCase(int position, StemPair stems, Dots dots, Seat seat) {}

    private static Stream<SeatCase> seatCases(Seat seat, Dots dots, StemPair stems, int... positions) {
        return Arrays.stream(positions).mapToObj(position -> new SeatCase(position, stems, dots, seat));
    }

    private static Stream<SeatCase> seatCases(Seat seat, Dots dots, int... positions) {
        return Stream.of(StemPair.BOTH_UP, StemPair.BOTH_DOWN)
            .flatMap(stems -> seatCases(seat, dots, stems, positions));
    }

    private static Stream<SeatCase> seatCasesInASpace(Dots dots) {
        return Stream.of(
            // Beyond the staff, and in the space just outside it with the tie away from the staff.
            seatCases(HALF_SPACE_SEAT, dots, -9, -7, 7, 9, 11),
            seatCases(HALF_SPACE_SEAT, dots, StemPair.BOTH_DOWN, -5),
            seatCases(HALF_SPACE_SEAT, dots, StemPair.BOTH_UP, 5),
            // Next to a staff line, toward it.
            seatCases(SPACE_BY_LINE_SEAT, dots, -3, -1, 1, 3),
            seatCases(SPACE_BY_LINE_SEAT, dots, StemPair.BOTH_UP, -5),
            seatCases(SPACE_BY_LINE_SEAT, dots, StemPair.BOTH_DOWN, 5)
        ).flatMap(cases -> cases);
    }

    /**
     * Positions grow downward, so a tie between two stems that point up is below a note, toward
     * positive positions.
     */
    static Stream<SeatCase> lilyPondSeatCases() {
        return Stream.of(
            seatCasesInASpace(Dots.NONE),
            seatCasesOnALineWithTheTieBelow(Dots.NONE),
            // On a staff line, into the staff.
            seatCases(LINE_SEAT_IN_STAFF, Dots.NONE, StemPair.BOTH_DOWN, -2, 0, 2, 4),
            // On a ledger line, or on the top line out of the staff.
            seatCases(LINE_SEAT_OUTSIDE_STAFF, Dots.NONE, StemPair.BOTH_DOWN, -10, -8, -6, -4, 6, 8, 10, 12),
            // The dot is level with the note, or on the other side of it from the tie.
            seatCasesInASpace(Dots.ONE),
            seatCasesOnALineWithTheTieBelow(Dots.ONE),
            // The tie goes over the dot.
            seatCases(DOT_SEAT, Dots.ONE, StemPair.BOTH_DOWN, -10, -8, -6, -4),
            seatCases(DOT_BY_LINE_SEAT, Dots.ONE, StemPair.BOTH_DOWN, -2, 0, 2, 4, 6, 8, 10, 12)
        ).flatMap(cases -> cases);
    }

    private static Stream<SeatCase> seatCasesOnALineWithTheTieBelow(Dots dots) {
        return Stream.concat(
            seatCases(LINE_SEAT_IN_STAFF, dots, StemPair.BOTH_UP, -4, -2, 0, 2),
            seatCases(LINE_SEAT_OUTSIDE_STAFF, dots, StemPair.BOTH_UP, -10, -8, -6, 4, 6, 8, 10, 12));
    }

    /**
     * The corpus is LilyPond 2.26, {@code Tie.control-points} of two quarter notes with both stems forced one
     * way, the first note with and without a dot. Three rules differ from its raw output. LilyPond moves a short
     * tie by up to 0.04 staff space to center it in a space, and the corpus holds the seat before that move. A tie
     * from the space just inside an outer staff line, toward that line, ends on the line in LilyPond; the corpus
     * holds the seat of every other space next to a line. A tie over a dot has a seat of
     * {@value #LILYPOND_DOT_SEAT_SS} staff space in LilyPond at positions -2 and 6 to 12, and at 0 to 4 when it is
     * wide, which puts its ends on a staff line or a ledger line; the corpus holds
     * {@value #LILYPOND_DOT_BY_LINE_SEAT_SS} there.
     *
     * <p>In LilyPond, a tie with a seat of {@value Staff#HALF_SPACE_SS} or {@value #LILYPOND_LINE_CLEARANCE_SS}
     * staff space attaches at the sides of the noteheads, and every tie with a larger seat attaches at their
     * centers.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("lilyPondSeatCases")
    void testATieSeatsAndAttachesAsLilyPondDoes(SeatCase testCase) {
        var position = new StaffPosition(testCase.position());
        var tie = layOutTie(new TiedPair(position, testCase.stems()), testCase.dots());

        assertThat(tie.seatSs()).as("seat").isCloseTo(testCase.seat().ss(), within(TOLERANCE_SS));
        assertEndsAttach(tie, testCase.seat().attachment());
    }

    @Test
    void testTheSeatCasesCoverEveryUndottedPosition() {
        var positions = staffPositions().map(StaffPosition::value).toList();

        for (var stems : List.of(StemPair.BOTH_UP, StemPair.BOTH_DOWN)) {
            assertThat(seatCasePositions(Dots.NONE, stems)).as("%s", stems).containsAll(positions);
        }
    }

    @Test
    void testTheSeatCasesCoverEveryDottedPositionOnALineWithTheTieAbove() {
        var positions = staffPositions().filter(StaffPosition::isOnLine).map(StaffPosition::value).toList();

        assertThat(seatCasePositions(Dots.ONE, StemPair.BOTH_DOWN)).containsAll(positions);
    }

    private static Stream<Integer> seatCasePositions(Dots dots, StemPair stems) {
        return lilyPondSeatCases()
            .filter(testCase -> testCase.dots() == dots && testCase.stems() == stems)
            .map(SeatCase::position);
    }

    private static boolean isLedgerLine(StaffPosition position) {
        return position.isOnLine() && position.isBeyondStaff();
    }

    static Stream<TiedPair> pairsBeyondTheStaffWithOpposedStems() {
        return tiedPairs(StaffPosition::isBeyondStaff, StemPair.UP_THEN_DOWN, StemPair.DOWN_THEN_UP);
    }

    static Stream<TiedPair> pairsOnLedgerLinesAboveTheStaffWithOpposedStems() {
        return tiedPairs(
            position -> isLedgerLine(position) && !position.isBelowMiddleLine(),
            StemPair.UP_THEN_DOWN, StemPair.DOWN_THEN_UP);
    }

    /** The corpus is the engraving rule: with opposed stems, a tie beyond the staff attaches at the sides of the noteheads. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsBeyondTheStaffWithOpposedStems")
    void testATieWithOpposedStemsSeatsAtTheSidesOfTheNoteheadsBeyondTheStaff(TiedPair pair) {
        var tie = layOutTie(pair, Dots.NONE);

        assertThat(tie.seatSs()).as("seat").isCloseTo(Staff.HALF_SPACE_SS, within(TOLERANCE_SS));
        assertEndsAttach(tie, Attachment.HEAD_SIDES);
    }

    /**
     * The seat cases in the staff, each with opposed stems in place of the two equal ones that put the tie on the
     * side where opposed stems put it.
     */
    static Stream<SeatCase> opposedStemCasesInTheStaff() {
        return lilyPondSeatCases()
            .filter(testCase -> {
                var position = new StaffPosition(testCase.position());
                var stemsForSide = position.isBelowMiddleLine() ? StemPair.BOTH_UP : StemPair.BOTH_DOWN;

                return !position.isBeyondStaff() && testCase.stems() == stemsForSide;
            })
            .flatMap(testCase -> Stream.of(StemPair.UP_THEN_DOWN, StemPair.DOWN_THEN_UP)
                .map(stems -> new SeatCase(testCase.position(), stems, testCase.dots(), testCase.seat())));
    }

    /**
     * The corpus is LilyPond 2.26, {@code Tie.control-points} of two quarter notes with opposed stems: the end that
     * faces a stem stops short of it, and the other end attaches as with equal stems.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("opposedStemCasesInTheStaff")
    void testATieWithOpposedStemsStopsShortOfTheStemThatItFaces(SeatCase testCase) {
        var tie = layOutTie(
            new TiedPair(new StaffPosition(testCase.position()), testCase.stems()), testCase.dots());

        assertThat(tie.seatSs()).as("seat").isCloseTo(testCase.seat().ss(), within(TOLERANCE_SS));
        assertEndsAttach(tie, testCase.seat().attachment());
    }

    /** The pairs whose first note has its stem on the side of the tie. */
    static Stream<TiedPair> pairsWithTheFirstStemOnTheSideOfTheTie() {
        return Stream.concat(
            tiedPairs(position -> !position.isBelowMiddleLine(), StemPair.UP_THEN_DOWN),
            tiedPairs(StaffPosition::isBelowMiddleLine, StemPair.DOWN_THEN_UP));
    }

    /** The corpus is LilyPond, which starts a tie past the box of the flag of its first note. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsWithTheFirstStemOnTheSideOfTheTie")
    void testATieStartsPastTheFlagOfItsFirstNote(TiedPair pair) {
        var tie = layOutTie(ElementType.QUAVER, pair, Dots.NONE);
        var flagBoundsSs = StemGeometry.flagBBoxLocalSs(tie.layout().placement().tie().anchor(), Beaming.UNBEAMED);

        assertThat(flagBoundsSs).isNotNull();
        assertThat(tie.layout().outerCurve().startXSs())
            .isCloseTo(tie.anchorXSs() + flagBoundsSs.rightSs() + TieLayout.NOTE_HEAD_GAP_SS, within(TOLERANCE_SS));
    }

    /**
     * The corpus is the engraving rule: a tie goes over the dot of its first note, and this comes
     * before the rule for opposed stems.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsOnLedgerLinesAboveTheStaffWithOpposedStems")
    void testATieWithOpposedStemsGoesOverTheDotOfItsFirstNoteOnALedgerLineAboveTheStaff(TiedPair pair) {
        var seatSs = layOutTie(pair, Dots.ONE).seatSs();

        assertThat(seatSs)
            .isCloseTo(
                layOutTie(new TiedPair(pair.position(), StemPair.BOTH_DOWN), Dots.ONE).seatSs(),
                within(TOLERANCE_SS))
            .isGreaterThan(Staff.HALF_SPACE_SS + TOLERANCE_SS);
    }

    static Stream<TiedPair> pairsOnLinesWithTheTieAbove() {
        return tiedPairs(StaffPosition::isOnLine, StemPair.BOTH_DOWN);
    }

    /** The corpus is the engraving rule: the dot stays on the line before, so the half that enters a line passes over none. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsOnLinesWithTheTieAbove")
    void testTheHalfThatEntersALineSeatsAsUndottedWhenItsFirstNoteIsDotted(TiedPair pair) {
        assertThat(enteringHalfBaseYSs(pair, Dots.ONE))
            .isCloseTo(enteringHalfBaseYSs(pair, Dots.NONE), within(TOLERANCE_SS));
    }

    private static double enteringHalfBaseYSs(TiedPair pair, Dots firstNoteDots) {
        var tieLayouts = LineLayouts.layOut(songTiedAcrossALineBreak(pair, firstNoteDots).getLine(1)).tieLayouts();

        assertThat(tieLayouts).as("the half that enters the line").hasSize(1);

        return tieLayouts.getFirst().outerCurve().baseYSs();
    }

    @Test
    void testAHalfWithNoRoomOnAnOverfullLineIsNotDrawn() {
        var fitting = atLineWidth(FITTING_LINE_WIDTH_SS, TieLayoutTest::songTiedAcrossALineBreak);
        var overfull = atLineWidth(OVERFULL_LINE_WIDTH_SS, TieLayoutTest::songTiedAcrossALineBreak);
        var overfullLayout = LineLayouts.layOut(overfull.getLine(0));

        assertThat(LineLayouts.layOut(fitting.getLine(0)).tieLayouts()).as("on a line that fits").hasSize(1);
        assertThat(overfullLayout.overflowsStaffWidth()).as("the line is overfull").isTrue();
        assertThat(overfullLayout.tieLayouts()).as("on the overfull line").isEmpty();
    }

    /** Where on its noteheads the ends of a tie attach. */
    private enum Attachment {
        HEAD_SIDES,
        HEAD_CENTERS
    }

    /** Which note of a tie across a line break a half is drawn on. */
    private enum Half {
        LEAVING,
        ENTERING
    }

    private record HalfCase(Half half, TiedPair pair) {}

    static Stream<HalfCase> halfCases() {
        return Stream.of(Half.values())
            .flatMap(half -> tiedPairs(_ -> true, StemPair.BOTH_UP, StemPair.BOTH_DOWN)
                .map(pair -> new HalfCase(half, pair)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halfCases")
    void testAHalfWhoseNoteStandsAtItsFarthestXIsTheLeastWidthWide(HalfCase testCase) {
        var line = songTiedAcrossALineBreak(testCase.pair()).getLine(testCase.half() == Half.LEAVING ? 0 : 1);
        var placement = onlyTieOf(line);
        var columns = LineLayouts.columnsOf(line);
        var column = columns.columns().getFirst();
        var limits = new LineCrossingLimits(ENTRY_XSS, EXIT_XSS, LineEndAnchor.STAFF);

        var farthestXSs = switch (testCase.half()) {
            case LEAVING -> TieLayout.maxAnchorXSs(placement, column, limits);
            case ENTERING -> TieLayout.minEndXSs(placement, column, limits);
        };
        column.setSpacedXSs(farthestXSs);
        var half = TieLayout.of(placement, columns, limits);

        assertThat(half).isNotNull();
        assertThat(half.outerCurve().widthSs()).isCloseTo(TieLayout.MIN_HALF_WIDTH_SS, within(TOLERANCE_SS));
    }

    /**
     * One tie of the corpus.
     *
     * @param heightSs from the ends to the control points of the center curve
     */
    private record HeightCase(double widthSs, double heightSs) {}

    static Stream<HeightCase> lilyPondHeightCases() {
        return Stream.of(
            new HeightCase(2.4980449991346134, 0.5841435593901725),
            new HeightCase(5.6, 0.7905636305567816),
            new HeightCase(11.6, 0.8960148077341383),
            new HeightCase(29.6, 0.9589397575799392)
        );
    }

    /**
     * The corpus is LilyPond 2.26, {@code Tie.control-points} of two tied quarter notes above the staff, set apart
     * with {@code Tie.minimum-length}. The height does not depend on the side of the staff.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("lilyPondHeightCases")
    void testATieThatMeetsNoStaffLineIsAsHighAsInLilyPond(HeightCase testCase) {
        var half = halfOfWidth(
            new TiedPair(FAR_BELOW_STAFF, StemPair.BOTH_UP), Dots.NONE, testCase.widthSs());

        assertThat(Math.abs(inkEdgeYSs(half, half.side()) - half.outerCurve().baseYSs()))
            .isCloseTo(
                BezierBow.APEX_RISE_FRACTION * testCase.heightSs() + LILYPOND_APEX_THICKNESS_SS / 2,
                within(TOLERANCE_SS));
    }

    private record WidthCase(TiedPair pair, Dots firstNoteDots, double widthSs) {}

    static Stream<WidthCase> widthsAtEveryPosition() {
        return Stream.of(Dots.NONE, Dots.ONE)
            .flatMap(dots -> tiedPairs(_ -> true, StemPair.BOTH_UP, StemPair.BOTH_DOWN)
                .flatMap(pair -> IntStream.rangeClosed(1, WIDTH_STEPS)
                    .mapToObj(step -> new WidthCase(pair, dots, step * TieLayout.MIN_HALF_WIDTH_SS))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("widthsAtEveryPosition")
    void testTheMiddleAndTheEndsOfATieTouchNoStaffLine(WidthCase testCase) {
        var half = halfOfWidth(testCase.pair(), testCase.firstNoteDots(), testCase.widthSs());
        var outerCurve = half.outerCurve();
        var ySign = Math.signum(outerCurve.riseSs());
        var outerInkYSs = inkEdgeYSs(half, half.side());
        var innerInkYSs = outerInkYSs - ySign * LILYPOND_APEX_THICKNESS_SS;
        var endHalfWidthSs = Math.abs(inkEdgeYSs(half, half.side().opposite()) - outerCurve.baseYSs());

        assertThat(ySign).as("side of the tie")
            .isEqualTo(testCase.pair().stems() == StemPair.BOTH_UP ? 1 : -1);

        for (var lineYSs = -Staff.STAFF_HALF_SS; lineYSs <= Staff.STAFF_HALF_SS; lineYSs++) {
            assertThat(Math.abs((outerInkYSs + innerInkYSs) / 2 - lineYSs))
                .as("the middle from the staff line at %s", lineYSs)
                .isGreaterThan((LILYPOND_APEX_THICKNESS_SS + EngravingConstants.LILYPOND_BASE_THICKNESS_SS) / 2);
            assertThat(Math.abs(outerCurve.baseYSs() - lineYSs))
                .as("the ends from the staff line at %s", lineYSs)
                .isGreaterThan(endHalfWidthSs + EngravingConstants.LILYPOND_BASE_THICKNESS_SS / 2);
        }
    }

    /** @return the Y of the edge of the painted ink of {@code tie} that is farthest toward {@code side} */
    private static double inkEdgeYSs(TieLayout tie, Direction side) {
        var boundsSs = tie.inkSs().getBounds2D();

        return side.isUp() ? boundsSs.getMinY() : boundsSs.getMaxY();
    }

    /** @return the half that leaves the line, drawn {@code widthSs} wide */
    private static TieLayout halfOfWidth(TiedPair pair, Dots firstNoteDots, double widthSs) {
        var line = songTiedAcrossALineBreak(pair, firstNoteDots).getLine(0);
        var placement = onlyTieOf(line);
        var columns = LineLayouts.columnsOf(line);
        var column = columns.columns().getFirst();
        var limits = new LineCrossingLimits(ENTRY_XSS, EXIT_XSS, LineEndAnchor.STAFF);
        var leastWidthXSs = TieLayout.maxAnchorXSs(placement, column, limits);
        column.setSpacedXSs(leastWidthXSs + TieLayout.MIN_HALF_WIDTH_SS - widthSs);

        var half = TieLayout.of(placement, columns, limits);

        assertThat(half).isNotNull();
        assertThat(half.outerCurve().widthSs()).as("width").isCloseTo(widthSs, within(TOLERANCE_SS));

        return half;
    }

    /** The ends of a tie on these lines are at the centers of the noteheads, so it passes the marks of its notes. */
    static Stream<TiedPair> pairsOnOuterLines() {
        return Stream.of(
            tiedPairs(position -> position.value() <= -StaffPosition.OUTERMOST_STAFF_LINE_SP && position.isOnLine(),
                StemPair.BOTH_DOWN),
            tiedPairs(position -> position.value() >= StaffPosition.OUTERMOST_STAFF_LINE_SP && position.isOnLine(),
                StemPair.BOTH_UP)
        ).flatMap(pairs -> pairs);
    }

    static Stream<TiedPair> pairsAboveOrOnTheTopLine() {
        return tiedPairs(position -> position.value() <= -StaffPosition.OUTERMOST_STAFF_LINE_SP, StemPair.BOTH_DOWN);
    }

    /** An invariant of stacking a mark after the tie of its note: it clears the tie by its padding, and no more. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsAboveOrOnTheTopLine")
    void testAFermataRestsOnTheTieOfItsNote(TiedPair pair) {
        var fermata = new FermataAttachment();
        var result = layOutTieWithMark(pair, new ElementWrite.PutAttachment(fermata));
        var fermataRectSs = result.decorationLayouts().requireDecorationLayout(fermata).inkRectSs();
        var inkUnderFermata = new Area(result.tieLayouts().getFirst().inkSs());
        var inkBoundsSs = inkUnderFermata.getBounds2D();
        inkUnderFermata.intersect(new Area(new Rectangle2D.Double(
            inkBoundsSs.getMinX(), inkBoundsSs.getMinY(),
            fermataRectSs.getMaxX() - inkBoundsSs.getMinX(), inkBoundsSs.getHeight())));

        assertThat(inkUnderFermata.getBounds2D().getMinY() - fermataRectSs.getMaxY())
            .isCloseTo(NoteAttachedStacker.FERMATA_PADDING_SS, within(STACKING_TOLERANCE_SS));
    }

    /**
     * An invariant of stacking a mark after the tie of its note. The accent is a wedge, so its ink clears the
     * tie and its box does not.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsOnOuterLines")
    void testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var accent = new Articulation(ArticulationType.ACCENT);
        var result = layOutTieWithMark(pair, new ElementWrite.PutArticulation(accent));
        var accentRectSs = result.decorationLayouts().requireDecorationLayout(accent).inkRectSs();
        var tie = result.tieLayouts().getFirst();
        var towardNoteYSign = -tie.side().ySign();
        var wedge = AccentShape.accent();
        var wedgeBoundsSs = wedge.getBounds2D();

        var tieInk = new Area(tie.inkSs());
        assertThat(tieInk.intersects(accentRectSs)).as("the tie enters the box of the accent").isTrue();

        tieInk.intersect(new Area(AffineTransform.getTranslateInstance(
            accentRectSs.getMinX() - wedgeBoundsSs.getMinX(),
            accentRectSs.getMinY() - wedgeBoundsSs.getMinY()
                + towardNoteYSign * (NoteAttachedStacker.ACCENT_PADDING_SS - STACKING_TOLERANCE_SS)
        ).createTransformedShape(wedge)));

        assertThat(tieInk.isEmpty()).as("an accent moved by its padding toward the tie still clears it").isTrue();
    }

    private static LayoutResult layOutTieWithMark(TiedPair pair, ElementWrite<? super NoteElement> addMark) {
        var position = pair.position().value();
        var anchor = note(position, pair.stems().first);
        var song = buildSong(line -> {
            line.append(anchor);
            line.append(note(position, pair.stems().second));
            line.line().addTie(anchor);
        });
        var line = song.getLine(0);
        song.withModification(() -> line.write(anchor, addMark));

        return LineLayouts.layOut(line);
    }

    private static Line.TiePlacement onlyTieOf(Line line) {
        var placements = line.ownedTies();

        assertThat(placements).hasSize(1);

        return placements.getFirst();
    }

    private static Song songTiedAcrossALineBreak() {
        return songTiedAcrossALineBreak(new TiedPair(FAR_BELOW_STAFF, StemPair.BOTH_UP));
    }

    private static Song songTiedAcrossALineBreak(TiedPair pair) {
        return songTiedAcrossALineBreak(pair, Dots.NONE);
    }

    private static Song songTiedAcrossALineBreak(TiedPair pair, Dots firstNoteDots) {
        var position = pair.position().value();
        var anchor = noteOfType(ElementType.CROTCHET, position, pair.stems().first, firstNoteDots);
        var song = buildSong(
            line -> line.append(anchor),
            line -> line.append(note(position, pair.stems().second)));
        song.withModification(() -> song.getLine(0).addTie(anchor));

        return song;
    }

    /**
     * A laid-out tie between two notes of one line.
     *
     * @param seatSs the distance from the notes to the ends, positive on the side the tie is drawn on
     */
    private record LaidOutTie(TieLayout layout, double anchorXSs, double endXSs, double seatSs) {}

    /**
     * Fails unless each end attaches at {@code attachment}, except an end that faces a stem, which must stop short
     * of the stem. The notes have no flag.
     */
    private static void assertEndsAttach(LaidOutTie tie, Attachment attachment) {
        var layout = tie.layout();
        var notes = layout.placement().tie();
        var headWidthSs = notes.anchor().getType().getElementWidthSs();
        var reachSs = attachment == Attachment.HEAD_SIDES ? headWidthSs : headWidthSs / 2;
        var insetSs = reachSs + TieLayout.NOTE_HEAD_GAP_SS;
        var stemInsetSs = headWidthSs + LILYPOND_STEM_GAP_SS;
        var side = layout.side();
        var startFacesStem = side == Direction.UP && notes.anchor().stemDirection() == Direction.UP;
        var endFacesStem = side == Direction.DOWN && notes.end().stemDirection() == Direction.DOWN;
        var curve = layout.outerCurve();

        assertThat(curve.startXSs())
            .as("start")
            .isCloseTo(tie.anchorXSs() + (startFacesStem ? stemInsetSs : insetSs), within(TOLERANCE_SS));
        assertThat(curve.endXSs())
            .as("end")
            .isCloseTo(tie.endXSs() + headWidthSs - (endFacesStem ? stemInsetSs : insetSs), within(TOLERANCE_SS));
    }

    private static LaidOutTie layOutTie(TiedPair pair, Dots firstNoteDots) {
        return layOutTie(ElementType.CROTCHET, pair, firstNoteDots);
    }

    private static LaidOutTie layOutTie(ElementType firstNoteType, TiedPair pair, Dots firstNoteDots) {
        var position = pair.position();
        var stems = pair.stems();
        var first = noteOfType(firstNoteType, position.value(), stems.first, firstNoteDots);
        var second = note(position.value(), stems.second);
        var song = buildSong(line -> {
            line.append(first);
            line.append(second);
            line.line().addTie(first);
        });

        var result = LineLayouts.layOut(song.getLine(0));
        var tieLayouts = result.tieLayouts();

        assertThat(tieLayouts).as("the two notes are tied").hasSize(1);

        var layout = tieLayouts.getFirst();
        var ySign = layout.side().ySign();

        return new LaidOutTie(
            layout,
            result.getElementXSs(first),
            result.getElementXSs(second),
            ySign * (layout.outerCurve().baseYSs() - position.toSs()));
    }
}
