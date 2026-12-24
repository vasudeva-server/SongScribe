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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.BarAppearance;
import songscribe.dom.ElementType;
import songscribe.dom.Ending;
import songscribe.dom.Line;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.engraving.EngravingConstants;
import songscribe.font.TextMeasurement;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.note;

/**
 * Which element each end of a volta bracket lands on, and which of that element's two volta
 * anchors it uses.
 *
 * <p>Every column here stands the same distance from the one before it, so a bracket end's X says
 * which column it came from. An expectation is therefore written as a
 * column index paired with the anchor the engraving rule names — never by running the
 * production formula a second time. The anchor offsets themselves are pinned independently
 * by {@code BarAppearanceTest}; what is under test is the selection.
 */
class EndingBracketGeometryTest extends UnitTest {

    private static final double COLUMN_PITCH_SS = 2.0;

    /** Any position: the note only has to carry an accidental. */
    private static final int ANCHOR_STAFF_POSITION = 0;

    private static final double TOLERANCE_SS = 1.0e-9;

    /** Opening, anchor note, note, split, note, note, closing. */
    private static final class StandardLine {
        static final int OPENING_INDEX = 0;

        static final int ANCHOR_INDEX = 1;

        static final int SPLIT_INDEX = 3;

        static final int END_INDEX = 6;
    }

    /**
     * The standard line with the ending ending on the note before the last element, so the
     * second bracket has a bar ahead of it to run on to.
     */
    private static final class RunOnLine {
        static final int END_INDEX = StandardLine.END_INDEX - 1;

        static final int BAR_INDEX = StandardLine.END_INDEX;
    }

    /** What splits the two brackets: an ending's split is always a right repeat. */
    private static final ElementType SPLIT_TYPE = ElementType.REPEAT_RIGHT;

    /** Every bar and repeat: what a bracket may run on to. */
    private static final List<ElementType> BAR_TYPES = barTypes().toList();

    /** A run-on row varies only what it runs on to, so it opens on a plain barline throughout. */
    private static final ElementType RUN_ON_OPENING_TYPE = ElementType.SINGLE_BARLINE;

    /** The stroke width of a bracket's path; its ink reaches half of this past the path. */
    private static final double STROKE_SS = EngravingConstants.VOLTA_BRACKET_SS;

    private static final double HALF_STROKE_SS = STROKE_SS / 2;

    private static final double REGION_FIRST_X1_SS = 5.0;

    private static final double REGION_SPLIT_X_SS = 10.0;

    private static final double REGION_SECOND_X2_SS = 16.0;

    /** How far a leg's ink hangs below the arm's top: the tick height below the arm's path, plus half the arm. */
    private static final double LEG_INK_BOTTOM_SS = HALF_STROKE_SS + EndingBracketGeometry.VOLTA_TICK_HEIGHT_SS;

    /** The regions of a bracket without a closing stroke: arm, left leg, label. */
    private static final int OPEN_REGION_COUNT = 3;

    /** The regions of a bracket with a closing stroke: arm, both legs, label. */
    private static final int CLOSED_REGION_COUNT = 4;

    /**
     * Checks where a bracket end lies against the column of the element it lands on, by the
     * engraving rule for that kind of element, stated as a difference from the column.
     */
    @FunctionalInterface
    private interface EndRule {

        void verify(double xSs, ElementColumn column, ElementType type);
    }

    /** A bar opens a bracket at its opening anchor, measured from the bar's column X. */
    private static final EndRule OPENS_ON_BAR = (xSs, column, type) ->
        assertThat(xSs - column.getXSs())
            .as("a bracket opening on a %s sits at the bar's opening anchor", type)
            .isCloseTo(barOf(type).openingAnchorSs(), within(TOLERANCE_SS));

    /** A bar closes a bracket at its closing anchor, measured from the bar's column X. */
    private static final EndRule CLOSES_ON_BAR = (xSs, column, type) ->
        assertThat(xSs - column.getXSs())
            .as("a bracket closing on a %s sits at the bar's closing anchor", type)
            .isCloseTo(barOf(type).closingAnchorSs(), within(TOLERANCE_SS));

    /** A note or a rest opens a bracket one accidental padding left of the column's left edge. */
    private static final EndRule OPENS_ON_NOTE_OR_REST = (xSs, column, type) ->
        assertThat(column.getLeftEdgeXSs() - xSs)
            .as("a bracket opening on a %s sits one accidental padding left of its left edge", type)
            .isCloseTo(AccidentalGeometry.ACCIDENTAL_PADDING_SS, within(TOLERANCE_SS));

    /** {@link #OPENS_ON_NOTE_OR_REST} on a note whose accidental sets its left edge apart from its origin. */
    private static final EndRule OPENS_ON_NOTE_WITH_ACCIDENTAL = (xSs, column, type) -> {
        assertThat(column.getLeftEdgeXSs())
            .as("the fixture tells the left edge from the origin only if the accidental sets them apart")
            .isLessThan(column.getXSs() - TOLERANCE_SS);
        OPENS_ON_NOTE_OR_REST.verify(xSs, column, type);
    };

    /** A note or a rest closes a bracket one augmentation-dot advance right of the column's right edge. */
    private static final EndRule CLOSES_ON_NOTE_OR_REST = (xSs, column, type) ->
        assertThat(xSs - column.getRightEdgeXSs())
            .as("a bracket closing on a %s sits one augmentation-dot advance right of its right edge", type)
            .isCloseTo(SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT), within(TOLERANCE_SS));

    /**
     * What may stand in front of the anchor note or rest ({@link Ending} refuses such an anchor behind
     * any other bar), the column the bracket opens on, and the rule for it: a single barline pulls the
     * bracket back to itself, a note or a rest is opened on directly.
     */
    private record OpeningEnd(ElementType type, int columnIndex, EndRule rule) {
    }

    /**
     * What the bracket may close on, the rule for it, and whether the bracket is struck through
     * there.
     */
    private record ClosingEnd(ElementType type, EndRule rule, boolean struckThrough) {
    }

    /** One way a bracket can be aligned: what it opens on and what it closes on. */
    private record Alignment(OpeningEnd opening, ClosingEnd closing) {

        @Override
        public String toString() {
            return "open=%s close=%s".formatted(opening.type(), closing.type());
        }
    }

    /** One way a bracket can be collided with: whether it has a closing stroke. */
    private record RegionCase(String description, boolean closed, int expectedRegionCount) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One way a bracket can run on: the bar it finds beyond its end note. */
    private record RunOn(ElementType following) {

        @Override
        public String toString() {
            return "following=%s".formatted(following);
        }
    }

    /** A line carrying one ending, with a stub column per element. */
    private record Fixture(Line line, Ending ending, List<ElementColumn> columns) {

        BracketRange.Pair bracketRanges() {
            return EndingBracketGeometry.computeBracketRanges(
                ending, line, element -> columns.get(line.getElementIndex(element)));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reachableAlignments")
    void testEachReachableAlignmentAnchorsToTheRuleElement(Alignment alignment) {
        var opening = alignment.opening();
        var closing = alignment.closing();
        var fixture = standardFixture(opening.type(), SPLIT_TYPE, closing.type());
        var ranges = fixture.bracketRanges();
        var columns = fixture.columns();

        var firstBracket = ranges.first();
        var secondBracket = ranges.second();

        opening.rule().verify(firstBracket.x1Ss(), columns.get(opening.columnIndex()), opening.type());
        CLOSES_ON_BAR.verify(firstBracket.x2Ss(), columns.get(StandardLine.SPLIT_INDEX), SPLIT_TYPE);
        OPENS_ON_BAR.verify(secondBracket.x1Ss(), columns.get(StandardLine.SPLIT_INDEX), SPLIT_TYPE);
        closing.rule().verify(secondBracket.x2Ss(), columns.get(StandardLine.END_INDEX), closing.type());

        assertThat(secondBracket.hasClosingStroke())
            .as("a bracket ending on a bar other than a single barline is struck through there; "
                + "one ending on a single barline, or on a note or a rest with no bar after it, stays open")
            .isEqualTo(closing.struckThrough());

        assertThat(firstBracket.hasClosingStroke())
            .as("the first bracket is always struck through, since the repeat loops back there")
            .isTrue();
    }

    /**
     * An ending whose end element is a note closes its second bracket on the bar or repeat that
     * follows the note, not on the note. This is the ordinary case in real music: a volta's
     * material ends on a note and a barline stands after it.
     *
     * <p>Only the selection is crossed here. Once the following bar is picked, the arithmetic is
     * the one {@code testEachReachableAlignmentAnchorsToTheRuleElement} already pins for an
     * ending that ends on that bar directly, so the rows vary what is picked — which bar stands
     * beyond the note — and hold the opening and the split constant.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("runOnAlignments")
    void testABracketClosingOnANoteRunsOnToTheFollowingBar(RunOn runOn) {
        var following = runOn.following();
        var fixture = runOnFixture(SPLIT_TYPE, following);
        var ranges = fixture.bracketRanges();
        var columns = fixture.columns();

        var secondBracket = ranges.second();

        assertThat(secondBracket.x2Ss() - columns.get(RunOnLine.END_INDEX).getRightEdgeXSs())
            .as("the second bracket passes over its end note")
            .isNotCloseTo(SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT), within(TOLERANCE_SS));
        CLOSES_ON_BAR.verify(secondBracket.x2Ss(), columns.get(RunOnLine.BAR_INDEX), following);

        assertThat(secondBracket.hasClosingStroke())
            .as("the bar run on to closes the bracket unless it is a single barline")
            .isEqualTo(following != ElementType.SINGLE_BARLINE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("regionCases")
    void testEachBracketReservesItsArmLegsAndLabel(RegionCase regionCase) {
        var first = new BracketRange(REGION_FIRST_X1_SS, REGION_SPLIT_X_SS, true);
        var second = new BracketRange(REGION_SPLIT_X_SS, REGION_SECOND_X2_SS, regionCase.closed());
        var brackets = new BracketRange.Pair(first, second);
        var originXSs = EndingBracketGeometry.inkLeftXSs(brackets);

        var regions = EndingBracketGeometry.computeCollisionRegions(brackets).all();

        assertThat(regions).hasSize(CLOSED_REGION_COUNT + regionCase.expectedRegionCount());

        for (var slot : BracketRange.Bracket.values()) {
            var bracket = brackets.get(slot);

            assertArm(regions, slot, bracket, originXSs);
            assertLeg(regions, slot + " left leg", bracket.x1Ss() - originXSs - HALF_STROKE_SS);
            assertLabel(regions, slot, bracket, originXSs);
        }

        assertLeg(regions, "first bracket's right leg", first.x2Ss() - originXSs - HALF_STROKE_SS);

        var secondRightLegXSs = second.x2Ss() - originXSs - HALF_STROKE_SS;

        if (regionCase.closed()) {
            assertLeg(regions, "second bracket's right leg", secondRightLegXSs);
        }
        else {
            assertThat(regions)
                .as("an open bracket has no right leg")
                .noneMatch(region -> Math.abs(region.xOffsetSs() - secondRightLegXSs) < TOLERANCE_SS);
        }
    }

    /** The arm reaches half a stroke past both of the bracket's paths and is one stroke high. */
    private static void assertArm(
        List<CollisionRegion> regions, BracketRange.Bracket slot, BracketRange bracket, double originXSs
    ) {
        assertThat(regions).as("%s arm", slot).anySatisfy(region -> {
            assertThat(region.xOffsetSs()).as("left edge")
                .isCloseTo(bracket.x1Ss() - HALF_STROKE_SS - originXSs, within(TOLERANCE_SS));
            assertThat(region.rightXSs()).as("right edge")
                .isCloseTo(bracket.x2Ss() + HALF_STROKE_SS - originXSs, within(TOLERANCE_SS));
            assertThat(region.yOffsetSs()).as("top edge").isCloseTo(0.0, within(TOLERANCE_SS));
            assertThat(region.heightSs()).as("height").isCloseTo(STROKE_SS, within(TOLERANCE_SS));
        });
    }

    /** A leg is one stroke wide, hangs from the arm's top, and ends the tick height below the arm's path. */
    private static void assertLeg(List<CollisionRegion> regions, String description, double leftXSs) {
        assertThat(regions).as(description).anySatisfy(region -> {
            assertThat(region.xOffsetSs()).as("left edge").isCloseTo(leftXSs, within(TOLERANCE_SS));
            assertThat(region.widthSs()).as("width").isCloseTo(STROKE_SS, within(TOLERANCE_SS));
            assertThat(region.yOffsetSs()).as("top edge").isCloseTo(0.0, within(TOLERANCE_SS));
            assertThat(region.bottomYSs()).as("bottom edge")
                .isCloseTo(LEG_INK_BOTTOM_SS, within(TOLERANCE_SS));
        });
    }

    /** The label's ink box sits at its inset right of the left leg's path and its offset below the arm's. */
    private static void assertLabel(
        List<CollisionRegion> regions, BracketRange.Bracket slot, BracketRange bracket, double originXSs
    ) {
        var labelBounds = EndingBracketGeometry.labelBoundsSs(slot);

        assertThat(regions).as("%s label", slot).anySatisfy(region -> {
            assertThat(region.xOffsetSs()).as("left edge").isCloseTo(
                bracket.x1Ss() + EndingBracketGeometry.LABEL_X_INSET_SS + labelBounds.getX() - originXSs,
                within(TOLERANCE_SS));
            assertThat(region.yOffsetSs()).as("top edge").isCloseTo(
                HALF_STROKE_SS + EndingBracketGeometry.LABEL_Y_OFFSET_SS, within(TOLERANCE_SS));
            assertThat(region.widthSs()).as("width").isCloseTo(labelBounds.getWidth(), within(TOLERANCE_SS));
            assertThat(region.heightSs()).as("height")
                .isCloseTo(TextMeasurement.inkHeight(labelBounds), within(TOLERANCE_SS));
        });
    }

    /** An open bracket has no right leg; a closed one does. */
    static Stream<RegionCase> regionCases() {
        return Stream.of(
            new RegionCase("open bracket", false, OPEN_REGION_COUNT),
            new RegionCase("closed bracket", true, CLOSED_REGION_COUNT));
    }

    /** Every opening paired with every closing: the cross product of the two axes. */
    static Stream<Alignment> reachableAlignments() {
        var openings = List.of(
            new OpeningEnd(ElementType.SINGLE_BARLINE, StandardLine.OPENING_INDEX, OPENS_ON_BAR),
            new OpeningEnd(ElementType.CROTCHET, StandardLine.ANCHOR_INDEX, OPENS_ON_NOTE_WITH_ACCIDENTAL),
            new OpeningEnd(ElementType.CROTCHET_REST, StandardLine.ANCHOR_INDEX, OPENS_ON_NOTE_OR_REST));
        var barClosings = Stream.of(ElementType.values())
            .filter(ElementType::isEndingTerminal)
            .map(type -> new ClosingEnd(type, CLOSES_ON_BAR, type != ElementType.SINGLE_BARLINE));
        var durationClosings = Stream.of(ElementType.CROTCHET, ElementType.CROTCHET_REST)
            .map(type -> new ClosingEnd(type, CLOSES_ON_NOTE_OR_REST, false));
        var closings = Stream.concat(barClosings, durationClosings).toList();

        return openings.stream().flatMap(opening ->
            closings.stream().map(closing -> new Alignment(opening, closing)));
    }

    /**
     * The rows of {@link #testABracketClosingOnANoteRunsOnToTheFollowingBar}: every bar a note's
     * bracket may run on to. The end element is a note, which the class contract of {@link Ending}
     * allows as an end, so no row is refused.
     */
    static Stream<RunOn> runOnAlignments() {
        return BAR_TYPES.stream().map(RunOn::new);
    }

    /**
     * The standard fixture line: the opening element, the anchor note or rest, a note, the split
     * repeat, two notes, and the closing element. A closing note or rest is followed by a note, so
     * the bracket has nothing beyond the end element to run on to.
     */
    private static Fixture standardFixture(
        ElementType opening, ElementType split, ElementType closing
    ) {
        return fixtureOf(standardElements(opening, split, closing), StandardLine.ANCHOR_INDEX, StandardLine.END_INDEX);
    }

    /**
     * The standard fixture line again, with {@code following} as its last element and the ending
     * ended on the note before it, so the second bracket has a bar ahead of it to run on to. The
     * opening is held at a single barline: what opens the bracket has no bearing on where the
     * other end of it lands.
     */
    private static Fixture runOnFixture(ElementType split, ElementType following) {
        return fixtureOf(
            standardElements(RUN_ON_OPENING_TYPE, split, following),
            StandardLine.ANCHOR_INDEX,
            RunOnLine.END_INDEX);
    }

    /**
     * The elements of the standard fixture line. A rest that opens the bracket is the anchor
     * itself; otherwise the anchor is a note with an accidental. A closing note or rest takes a note
     * behind it, so that the bracket cannot run on past the element the ending ends on.
     */
    private static List<StaffElement> standardElements(
        ElementType opening, ElementType split, ElementType closing
    ) {
        var elements = new ArrayList<StaffElement>();
        elements.add(elementOf(opening));
        elements.add(opening == ElementType.CROTCHET_REST
            ? crotchetRest()
            : note(ANCHOR_STAFF_POSITION, Accidental.SHARP));
        elements.add(crotchet());
        elements.add(elementOf(split));
        elements.add(crotchet());
        elements.add(crotchet());
        elements.add(elementOf(closing));

        if (!closing.isBar()) {
            elements.add(crotchet());
        }

        return elements;
    }

    /** A bar of {@code type}, a crotchet or a crotchet rest: the types the fixture's rows use. */
    private static StaffElement elementOf(ElementType type) {
        if (type.isBar()) {
            return bar(type);
        }

        if (type == ElementType.CROTCHET) {
            return crotchet();
        }

        if (type == ElementType.CROTCHET_REST) {
            return crotchetRest();
        }

        throw new IllegalArgumentException("the fixture has no element of type " + type);
    }

    /** A one-line song of {@code elements}, carrying one ending, with a stub column per element. */
    private static Fixture fixtureOf(List<StaffElement> elements, int anchorIndex, int endIndex) {
        var song = SongFactory.buildSong(line -> {
            for (var element : elements) {
                line.append(element);
            }
        });
        var line = song.getLine(0);
        var ending = addInEdit(song, () -> endingOver(line, new ElementRange(anchorIndex, endIndex)));
        var columns = new ArrayList<ElementColumn>(elements.size());

        for (var index = 0; index < elements.size(); index++) {
            columns.add(column(index, elements.get(index)));
        }

        return new Fixture(line, ending, List.copyOf(columns));
    }

    private static ElementColumn column(int index, StaffElement element) {
        var column = new ElementColumn(
            element, new ElementColumn.NoLyric(), null, LineLayouts.LYRIC_MEASUREMENT.metrics().widths());

        column.setXSs(columnXSs(index));

        return column;
    }

    private static double columnXSs(int index) {
        return index * COLUMN_PITCH_SS;
    }

    private static BarAppearance barOf(ElementType type) {
        return (BarAppearance) type.appearance();
    }
}
