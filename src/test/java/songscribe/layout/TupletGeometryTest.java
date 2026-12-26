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

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.NoteValue;
import songscribe.dom.SpanFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.engraving.Staff;
import songscribe.engraving.StemMetrics;
import songscribe.engraving.TupletMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.SpanFactory.tupletOver;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * Where the arms of a tuplet bracket stand, the line that the bracket stays above, and where the ink
 * of the number lies in the mark.
 */
class TupletGeometryTest extends UnitTest {

    private static final double TOLERANCE_SS = 1.0e-9;

    private static final int SEPTUPLET_NORMAL_NOTES = 4;

    /** How finely each side of the number's ink box is sampled. */
    private static final int INK_SAMPLES_PER_SIDE = 10;

    private static final double NEAR_X_SS = 4.0;

    private static final double FAR_X_SS = 8.0;

    /** Staff positions, which grow downward. */
    private static final int LOW_POSITION = 2;

    private static final int MIDDLE_POSITION = 1;

    private static final int HIGH_POSITION = 0;

    /** Far enough apart that the tops between them make a contour steeper than the limit. */
    private static final int VERY_LOW_POSITION = 10;

    private static final int VERY_HIGH_POSITION = -10;

    /** Obstacle tops, all above the staff-top ceiling; layout Y is negative upward. */
    private static final double LOW_TOP_Y_SS = -4.0;

    private static final double MIDDLE_TOP_Y_SS = -4.5;

    private static final double HIGH_TOP_Y_SS = -6.0;

    private static final double PEAK_TOP_Y_SS = -9.0;

    private static final double VERY_HIGH_TOP_Y_SS = -30.0;

    /** The Y that a top inside the staff counts as reaching. */
    private static final double CEILING_Y_SS = -(Staff.STAFF_HALF_SS + TupletMetrics.STAFF_PADDING_SS);

    /** Tops inside the staff. */
    private static final double LOW_TOP_IN_STAFF_Y_SS = -0.5;

    private static final double HIGH_TOP_IN_STAFF_Y_SS = -1.5;

    /** A down-stem note: its bound edges are the two edges of its head. */
    private static final Stem.Forced DOWN = new Stem.Forced(Direction.DOWN);

    private static final Stem.Forced UP = new Stem.Forced(Direction.UP);

    private static final double HEAD_WIDTH_SS = quaver().getGlyphWidthSs();

    /**
     * @param anchor       makes the anchor element
     * @param leftInsetSs  how far right of the anchor's X the bound edge of the anchor lies
     * @param end          makes the end element, whose glyph's right edge is its bound edge
     * @param elementRunSs from the anchor's X to the end element's X
     * @param expectedRunSs the width of the bracket's run
     */
    private record ArmCase(
        String description,
        Supplier<StaffElement> anchor,
        double leftInsetSs,
        Supplier<StaffElement> end,
        double elementRunSs,
        double expectedRunSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One spanned column that is not a rest. */
    private record Spanned(
        Supplier<StaffElement> element,
        double xSs,
        double topYSs,
        List<TupletGeometry.ScriptObstacle> scripts
    ) {

        private Spanned(Supplier<StaffElement> element, double xSs, double topYSs) {
            this(element, xSs, topYSs, List.of());
        }
    }

    /** The first or the last element of a tuplet, which can be a rest. */
    private record EndElement(Supplier<StaffElement> element, double xSs) {

        private EndElement(Spanned spanned) {
            this(spanned.element(), spanned.xSs());
        }

        private ElementColumn toColumn() {
            return column(element.get(), xSs);
        }
    }

    /**
     * @param spanned        the spanned columns that are not rests
     * @param expectedRiseSs the rise of the line over the run
     */
    private record ClearanceCase(
        String description,
        EndElement anchor,
        List<Spanned> spanned,
        EndElement end,
        double expectedRiseSs
    ) {

        /** A tuplet that neither starts nor ends on a rest. */
        private ClearanceCase(String description, List<Spanned> spanned, double expectedRiseSs) {
            this(description, new EndElement(spanned.getFirst()), spanned, new EndElement(spanned.getLast()),
                expectedRiseSs);
        }

        private List<TupletGeometry.ColumnObstacle> obstacles() {
            return spanned.stream()
                .map(note -> new TupletGeometry.ColumnObstacle(
                    column(note.element().get(), note.xSs()), note.topYSs(), note.scripts()))
                .toList();
        }

        private TupletGeometry.BracketExtent extent() {
            return TupletGeometry.BracketExtent.of(new LineColumns.SpanColumns(anchor.toColumn(), end.toColumn()));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /** @param touchedXSs an X at which the line is at {@code expectedYSs} */
    private record CeilingCase(ClearanceCase clearance, double touchedXSs, double expectedYSs) {

        @Override
        public String toString() {
            return clearance.description();
        }
    }

    /**
     * @param line      makes a line that holds one tuplet
     * @param style     how the tuplet is marked
     * @param slopeSign the sign of the mark's rise over its run, in layout Y
     */
    private record MarkCase(String description, Supplier<Line> line, TupletGeometry.Style style, double slopeSign) {

        /** Lays the line out, and checks that the tuplet is the one that the row describes. */
        private LaidOutMark laidOut() {
            var result = LineLayouts.layOut(line.get());
            var tuplets = result.decorationLayouts().tuplets();
            assertThat(tuplets).as("the fixture's tuplets").hasSize(1);

            var entry = tuplets.entrySet().iterator().next();
            var tuplet = entry.getKey();
            var mark = entry.getValue();
            assertThat(TupletGeometry.Style.from(tuplet)).as("the fixture's style").isEqualTo(style);
            var riseSs = mark.boxTopYAtSs(mark.xSs() + mark.widthSs()) - mark.ySs();
            assertThat(Math.signum(riseSs)).as("the fixture's slope").isEqualTo(slopeSign);
            var extent = TupletGeometry.BracketExtent.of(new LineColumns.SpanColumns(
                result.requireElementColumn(tuplet.getAnchorElement()),
                result.requireElementColumn(tuplet.getEndElement())));

            return new LaidOutMark(mark, extent);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private record LaidOutMark(TupletGeometry.PlacedMark mark, TupletGeometry.BracketExtent extent) {

        /** The visual bounds of the number's glyphs, placed at the number's origin. */
        private Rectangle2D numberInkSs() {
            var inkSs = mark.numberGlyphs().getVisualBounds();
            var originSs = mark.numberOriginSs();

            return new Rectangle2D.Double(
                originSs.getX() + inkSs.getX(),
                originSs.getY() + inkSs.getY(),
                inkSs.getWidth(),
                inkSs.getHeight());
        }
    }

    @FunctionalInterface
    private interface TupletMaker {
        Tuplet over(Line line, ElementRange range, NoteValue value);
    }

    @ParameterizedTest
    @EnumSource(value = TupletGeometry.Style.class, names = "BRACKETED", mode = EnumSource.Mode.EXCLUDE)
    void testTheMarkStandsAtTheSameHeightAboveWhatItClearsInEveryStyle(TupletGeometry.Style style) {
        var bracketed = TupletGeometry.Style.BRACKETED;

        assertThat(style.marginSs() + style.heightSs())
            .isCloseTo(bracketed.marginSs() + bracketed.heightSs(), within(TOLERANCE_SS));
    }

    @Test
    void testTheBracketLineStandsThePaddingAboveWhatItClears() {
        // The box of a bracket ends at the bottom of the arms, which hang from the bracket line.
        var lineAboveClearedSs =
            TupletGeometry.Style.BRACKETED.marginSs() + TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;

        assertThat(lineAboveClearedSs).isCloseTo(TupletMetrics.BRACKET_PADDING_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("armCases")
    void testTheArmsStandOutsideTheBoundEdgesOfTheEndsOfTheRun(ArmCase armCase) {
        var runStartXSs = NEAR_X_SS;
        var anchorColumn = column(armCase.anchor().get(), 0);
        var endElement = armCase.end().get();
        var endColumn = column(endElement, armCase.elementRunSs());
        var expectedLeftArmXSs = runStartXSs + armCase.leftInsetSs() - TupletMetrics.ARM_EXTENSION_SS;
        var expectedRightArmXSs = runStartXSs + armCase.expectedRunSs() + endElement.getGlyphWidthSs()
            + TupletMetrics.ARM_EXTENSION_SS;
        var halfStrokeSs = TupletMetrics.BRACKET_STROKE_SS / 2;

        var extent = TupletGeometry.BracketExtent.of(new LineColumns.SpanColumns(anchorColumn, endColumn))
            .shiftedBy(runStartXSs);

        assertThat(extent.run().xSs()).isCloseTo(runStartXSs, within(TOLERANCE_SS));
        assertThat(extent.run().widthSs()).isCloseTo(armCase.expectedRunSs(), within(TOLERANCE_SS));
        assertThat(extent.arms().xSs()).isCloseTo(expectedLeftArmXSs, within(TOLERANCE_SS));
        assertThat(extent.arms().rightXSs()).isCloseTo(expectedRightArmXSs, within(TOLERANCE_SS));
        assertThat(extent.inkFootprint().xSs())
            .isCloseTo(expectedLeftArmXSs - halfStrokeSs, within(TOLERANCE_SS));
        assertThat(extent.inkFootprint().rightXSs())
            .isCloseTo(expectedRightArmXSs + halfStrokeSs, within(TOLERANCE_SS));
    }

    static Stream<ArmCase> armCases() {
        Supplier<StaffElement> downStem = () -> quaver(HIGH_POSITION, DOWN);
        Supplier<StaffElement> upStem = () -> quaver(HIGH_POSITION, UP);
        Supplier<StaffElement> rest = () -> quaverRest();

        return Stream.of(
            new ArmCase("a down-stem anchor is bounded by its head", downStem, 0, downStem, FAR_X_SS, FAR_X_SS),
            new ArmCase("an up-stem anchor is bounded by its stem",
                upStem, HEAD_WIDTH_SS - StemMetrics.thicknessSs(), downStem, FAR_X_SS, FAR_X_SS),
            new ArmCase("an anchor that draws no stem is bounded by its head, although it is forced up",
                () -> noteOfType(ElementType.SEMIBREVE, HIGH_POSITION, UP, Dots.NONE),
                0, downStem, FAR_X_SS, FAR_X_SS),
            new ArmCase("a rest anchor is bounded by its left edge", rest, 0, downStem, FAR_X_SS, FAR_X_SS),
            new ArmCase("an up-stem end note is bounded by its head", downStem, 0, upStem, FAR_X_SS, FAR_X_SS),
            new ArmCase("a rest at the end is bounded by its right edge", downStem, 0, rest, FAR_X_SS, FAR_X_SS),
            new ArmCase("a run of no width is widened",
                downStem, 0, downStem, 0, TupletGeometry.MIN_RUN_WIDTH_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clearanceCases")
    void testTheClearanceLineFollowsTheContourAndTouchesTheHighestObstacle(ClearanceCase clearanceCase) {
        var obstacles = clearanceCase.obstacles();
        var first = obstacles.getFirst();
        var last = obstacles.getLast();
        var extent = clearanceCase.extent();

        var line = extent.clearanceChord(obstacles);

        var riseSs = line.yEndSs() - line.yStartSs();
        assertThat(line.xStartSs()).isCloseTo(extent.run().xSs(), within(TOLERANCE_SS));
        assertThat(line.xEndSs()).isCloseTo(extent.run().rightXSs(), within(TOLERANCE_SS));
        assertThat(riseSs).as("rise").isCloseTo(clearanceCase.expectedRiseSs(), within(TOLERANCE_SS));

        var depthsBelowTheLine = new ArrayList<Double>();

        for (var obstacle : obstacles) {
            depthsBelowTheLine.add(
                obstacle.topYSs() - yAtSs(line, obstacle.column().getXSs()));

            for (var script : obstacle.scripts()) {
                depthsBelowTheLine.add(script.topYSs() - yAtSs(line, script.centerXSs()));
            }
        }

        depthsBelowTheLine.add(first.topYSs() - yAtSs(line, extent.arms().xSs()));
        depthsBelowTheLine.add(last.topYSs() - yAtSs(line, extent.arms().rightXSs()));

        assertThat(depthsBelowTheLine.stream().mapToDouble(Double::doubleValue).min().orElseThrow())
            .as("no top is above the line, and one is on it")
            .isCloseTo(0.0, within(TOLERANCE_SS));
    }

    static Stream<ClearanceCase> clearanceCases() {
        Supplier<StaffElement> low = () -> quaver(LOW_POSITION, DOWN);
        Supplier<StaffElement> middle = () -> quaver(MIDDLE_POSITION, DOWN);
        Supplier<StaffElement> high = () -> quaver(HIGH_POSITION, DOWN);
        Supplier<StaffElement> rest = () -> quaverRest();

        return Stream.of(
            new ClearanceCase("a rising contour makes the line rise by its slope",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(middle, NEAR_X_SS, MIDDLE_TOP_Y_SS),
                    new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, 0, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("a falling contour makes the line fall by its slope",
                List.of(
                    new Spanned(high, 0, HIGH_TOP_Y_SS),
                    new Spanned(low, FAR_X_SS, LOW_TOP_Y_SS)),
                contourRiseSs(LOW_TOP_Y_SS - HIGH_TOP_Y_SS, 0, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("level when the tops rise and the heads fall",
                List.of(
                    new Spanned(high, 0, LOW_TOP_Y_SS),
                    new Spanned(low, FAR_X_SS, HIGH_TOP_Y_SS)),
                0),
            new ClearanceCase("level when the heads are level",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(low, FAR_X_SS, HIGH_TOP_Y_SS)),
                0),
            new ClearanceCase("level over a single note",
                List.of(new Spanned(low, 0, LOW_TOP_Y_SS)),
                0),
            new ClearanceCase("a rise is never steeper than the limit",
                List.of(
                    new Spanned(() -> quaver(VERY_LOW_POSITION, DOWN), 0, LOW_TOP_Y_SS),
                    new Spanned(() -> quaver(VERY_HIGH_POSITION, DOWN), NEAR_X_SS, VERY_HIGH_TOP_Y_SS)),
                -TupletMetrics.MAX_SLOPE_FACTOR * NEAR_X_SS),
            new ClearanceCase("a fall is never steeper than the limit",
                List.of(
                    new Spanned(() -> quaver(VERY_HIGH_POSITION, DOWN), 0, VERY_HIGH_TOP_Y_SS),
                    new Spanned(() -> quaver(VERY_LOW_POSITION, DOWN), NEAR_X_SS, LOW_TOP_Y_SS)),
                TupletMetrics.MAX_SLOPE_FACTOR * NEAR_X_SS),
            new ClearanceCase("a rest, a barline and two notes: the contour is read from the notes",
                new EndElement(rest, 0),
                List.of(
                    new Spanned(() -> singleBarline(), NEAR_X_SS / 2, LOW_TOP_Y_SS),
                    new Spanned(low, NEAR_X_SS, LOW_TOP_Y_SS),
                    new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                new EndElement(high, FAR_X_SS),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, NEAR_X_SS, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("a rest before two notes does not count toward the slope",
                new EndElement(rest, 0),
                List.of(
                    new Spanned(low, NEAR_X_SS, LOW_TOP_Y_SS),
                    new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                new EndElement(high, FAR_X_SS),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, NEAR_X_SS, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("a rest after two notes does not count toward the slope",
                new EndElement(low, 0),
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(high, NEAR_X_SS, HIGH_TOP_Y_SS)),
                new EndElement(rest, FAR_X_SS),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, 0, NEAR_X_SS, FAR_X_SS)),
            new ClearanceCase("a middle note above both ends lifts a tilted line",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(middle, NEAR_X_SS, PEAK_TOP_Y_SS),
                    new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, 0, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("an articulation above every column lifts a tilted line",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(middle, NEAR_X_SS, MIDDLE_TOP_Y_SS,
                        List.of(new TupletGeometry.ScriptObstacle(PEAK_TOP_Y_SS, NEAR_X_SS + HEAD_WIDTH_SS / 2))),
                    new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                contourRiseSs(HIGH_TOP_Y_SS - LOW_TOP_Y_SS, 0, FAR_X_SS, FAR_X_SS)),
            new ClearanceCase("a column above both ends lifts the line",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS),
                    new Spanned(high, NEAR_X_SS, PEAK_TOP_Y_SS),
                    new Spanned(low, FAR_X_SS, LOW_TOP_Y_SS)),
                0),
            new ClearanceCase("a script above every column lifts the line",
                List.of(
                    new Spanned(low, 0, LOW_TOP_Y_SS,
                        List.of(new TupletGeometry.ScriptObstacle(PEAK_TOP_Y_SS, HEAD_WIDTH_SS / 2))),
                    new Spanned(low, FAR_X_SS, LOW_TOP_Y_SS)),
                0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ceilingCases")
    void testATopInsideTheStaffCountsAsReachingTheCeilingAboveIt(CeilingCase ceilingCase) {
        var clearance = ceilingCase.clearance();
        var extent = clearance.extent();

        var line = extent.clearanceChord(clearance.obstacles());

        var riseSs = line.yEndSs() - line.yStartSs();
        assertThat(riseSs).as("rise").isCloseTo(clearance.expectedRiseSs(), within(TOLERANCE_SS));
        assertThat(yAtSs(line, ceilingCase.touchedXSs()))
            .isCloseTo(ceilingCase.expectedYSs(), within(TOLERANCE_SS));
    }

    static Stream<CeilingCase> ceilingCases() {
        Supplier<StaffElement> low = () -> quaver(LOW_POSITION, DOWN);
        Supplier<StaffElement> high = () -> quaver(HIGH_POSITION, DOWN);

        return Stream.of(
            new CeilingCase(
                new ClearanceCase("level at the ceiling when both tops are inside the staff",
                    List.of(
                        new Spanned(low, 0, LOW_TOP_IN_STAFF_Y_SS),
                        new Spanned(high, FAR_X_SS, HIGH_TOP_IN_STAFF_Y_SS)),
                    0),
                0, CEILING_Y_SS),
            new CeilingCase(
                new ClearanceCase("rises from the ceiling when only the first top is inside the staff",
                    List.of(
                        new Spanned(low, 0, LOW_TOP_IN_STAFF_Y_SS),
                        new Spanned(high, FAR_X_SS, HIGH_TOP_Y_SS)),
                    contourRiseSs(HIGH_TOP_Y_SS - CEILING_Y_SS, 0, FAR_X_SS, FAR_X_SS)),
                FAR_X_SS, HIGH_TOP_Y_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testTheOutlineHoldsTheInkBoxOfTheNumber(MarkCase markCase) {
        var laidOut = markCase.laidOut();

        var outlineSs = laidOut.mark().inkOutlineSs();

        var inkSs = laidOut.numberInkSs();

        for (var i = 0; i < INK_SAMPLES_PER_SIDE; i++) {
            for (var j = 0; j < INK_SAMPLES_PER_SIDE; j++) {
                // The middle of each cell, so that no sample lies on the edge of the box.
                var xSs = inkSs.getX() + inkSs.getWidth() * (2 * i + 1) / (2 * INK_SAMPLES_PER_SIDE);
                var ySs = inkSs.getY() + inkSs.getHeight() * (2 * j + 1) / (2 * INK_SAMPLES_PER_SIDE);

                assertThat(outlineSs.contains(xSs, ySs)).as("the ink at %s, %s", xSs, ySs).isTrue();
            }
        }
    }

    @Test
    void testTheInkOfTheNumberIsCenteredInTheGapOfABracket() {
        var laidOut = new MarkCase("a level bracketed septuplet",
            () -> bracketedLine(TupletGeometryTest::septupletOver, -6, -6, -6, -6, -6, -6, -6),
            TupletGeometry.Style.BRACKETED, 0).laidOut();
        var arms = laidOut.mark().armPathsSs();
        var leftPath = arms.getFirst();
        var gapCenterXSs = (leftPath[leftPath.length - 1].getX() + arms.getLast()[0].getX()) / 2;

        assertThat(inkStartOffsetSs(laidOut.mark())).isNotCloseTo(0, within(TOLERANCE_SS));
        assertThat(laidOut.numberInkSs().getCenterX()).isCloseTo(gapCenterXSs, within(TOLERANCE_SS));
    }

    @Test
    void testANumberAloneStartsHalfItsInkWidthLeftOfTheCenter() {
        var laidOut = new MarkCase("a level septuplet with no bracket",
            () -> numberOnlyLine(TupletGeometryTest::septupletOver, 0, 0, 0, 0, 0, 0, 0),
            TupletGeometry.Style.NUMBER_ONLY, 0).laidOut();
        var arms = laidOut.extent().arms();
        var centerXSs = (arms.xSs() + arms.rightXSs()) / 2;
        var originXSs = laidOut.mark().numberOriginSs().getX();

        assertThat(inkStartOffsetSs(laidOut.mark())).isNotCloseTo(0, within(TOLERANCE_SS));
        assertThat(originXSs)
            .isCloseTo(centerXSs - laidOut.numberInkSs().getWidth() / 2, within(TOLERANCE_SS));
    }

    /** How far right of its origin the ink of the number starts, where the two placements differ. */
    private static double inkStartOffsetSs(TupletGeometry.PlacedMark mark) {
        return mark.numberGlyphs().getVisualBounds().getX();
    }

    private static Tuplet septupletOver(Line line, ElementRange range, NoteValue value) {
        return tupletOver(line, range, TupletGrade.SEPTUPLET, ratioOf(SEPTUPLET_NORMAL_NOTES, value));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testTheInkOfTheNumberLiesInsideTheReservedBox(MarkCase markCase) {
        var laidOut = markCase.laidOut();
        var mark = laidOut.mark();

        var inkSs = laidOut.numberInkSs();

        var boxTopYSs = mark.boxTopYAtSs(inkSs.getCenterX());
        assertThat(inkSs.getMinY()).as("top of the ink").isGreaterThanOrEqualTo(boxTopYSs - TOLERANCE_SS);
        assertThat(inkSs.getMaxY()).as("bottom of the ink")
            .isLessThanOrEqualTo(boxTopYSs + mark.heightSs() + TOLERANCE_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testTheHalvesOfABracketStandClearOfTheNumberAndANumberAloneHasNone(MarkCase markCase) {
        var laidOut = markCase.laidOut();

        var paths = laidOut.mark().armPathsSs();

        if (markCase.style() == TupletGeometry.Style.NUMBER_ONLY) {
            assertThat(paths).isEmpty();
            return;
        }

        var inkSs = laidOut.numberInkSs();
        var leftPath = paths.getFirst();
        var gapLeftOfInkSs = inkSs.getMinX() - leftPath[leftPath.length - 1].getX();
        var gapRightOfInkSs = paths.getLast()[0].getX() - inkSs.getMaxX();
        assertThat(gapLeftOfInkSs).as("gap left of the ink")
            .isGreaterThanOrEqualTo(TupletMetrics.NUMBER_GAP_SS - TOLERANCE_SS);
        assertThat(gapRightOfInkSs).as("gap right of the ink")
            .isGreaterThanOrEqualTo(TupletMetrics.NUMBER_GAP_SS - TOLERANCE_SS);
    }

    @Test
    void testMarkCasesCoverEveryStyle() {
        assertThat(markCases().map(MarkCase::style)).contains(TupletGeometry.Style.values());
    }

    static Stream<MarkCase> markCases() {
        var bracketed = TupletGeometry.Style.BRACKETED;
        var numberOnly = TupletGeometry.Style.NUMBER_ONLY;

        return Stream.of(
            new MarkCase("a level bracketed triplet",
                () -> bracketedLine(SpanFactory::tripletOver, -6, -6, -6), bracketed, 0),
            new MarkCase("an ascending bracketed triplet",
                () -> bracketedLine(SpanFactory::tripletOver, 0, -4, -8), bracketed, -1),
            new MarkCase("a descending bracketed triplet",
                () -> bracketedLine(SpanFactory::tripletOver, -8, -4, 0), bracketed, 1),
            new MarkCase("a level bracketed duplet",
                () -> bracketedLine(SpanFactory::dupletOver, -6, -6), bracketed, 0),
            new MarkCase("an ascending triplet with no bracket",
                () -> numberOnlyLine(SpanFactory::tripletOver, 0, -2, -4), numberOnly, -1),
            new MarkCase("a level duplet with no bracket",
                () -> numberOnlyLine(SpanFactory::dupletOver, 0, 0), numberOnly, 0));
    }

    /** A line of quavers with no beam, which one tuplet covers. */
    private static Line bracketedLine(TupletMaker tuplet, int... staffPositions) {
        var line = lineOfQuavers(Stem.AUTO, staffPositions);
        addInEdit(line.getSong(), () -> tuplet.over(line, wholeOf(staffPositions), NoteValue.EIGHTH));

        return line;
    }

    /** A line of quavers that one beam and one tuplet cover, with an up-stem on the anchor. */
    private static Line numberOnlyLine(TupletMaker tuplet, int... staffPositions) {
        var line = lineOfQuavers(UP, staffPositions);
        var range = wholeOf(staffPositions);
        addInEdit(line.getSong(), () -> beamOver(line, range));
        addInEdit(line.getSong(), () -> tuplet.over(line, range, NoteValue.EIGHTH));

        return line;
    }

    private static Line lineOfQuavers(Stem anchorStem, int... staffPositions) {
        return buildSong(draft -> {
            for (var i = 0; i < staffPositions.length; i++) {
                draft.append(quaver(staffPositions[i], i == 0 ? anchorStem : Stem.AUTO));
            }
        }).getLine(0);
    }

    private static ElementRange wholeOf(int... staffPositions) {
        return new ElementRange(0, staffPositions.length - 1);
    }

    /**
     * @param tipRiseSs from the top of the first note to the top of the last
     * @param fromXSs    the X of the first note, whose head bounds it at the left
     * @param toXSs      the X of the last note
     * @param runWidthSs the width of the bracket's run
     */
    private static double contourRiseSs(double tipRiseSs, double fromXSs, double toXSs, double runWidthSs) {
        return tipRiseSs / (toXSs + HEAD_WIDTH_SS - fromXSs) * runWidthSs;
    }

    /** The straight line through the ends of the chord, which the arms reach beyond. */
    private static double yAtSs(Chord line, double xSs) {
        var slope = (line.yEndSs() - line.yStartSs()) / (line.xEndSs() - line.xStartSs());

        return line.yStartSs() + slope * (xSs - line.xStartSs());
    }

    private static ElementColumn column(StaffElement element, double xSs) {
        var column = LineLayouts.bareColumn(element);

        column.setSpacedXSs(xSs);

        return column;
    }
}
