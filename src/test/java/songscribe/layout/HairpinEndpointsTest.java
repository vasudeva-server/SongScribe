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

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.engraving.HairpinMetrics;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.songOfQuavers;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.hairpinOver;

/**
 * The contract of {@link HairpinEndpoints#footprint}.
 *
 * <p>Every column here has the same width and the same distance from the one before it, so a
 * tip's X says which rule placed it. An expectation compares the tip to the tip another
 * arrangement gives, or to the column, and never restates the formula of a tip. The two paddings
 * of the contract are checked as distances: {@link HairpinMetrics#BACK_TO_BACK_PADDING_SS} from a
 * notehead center, and {@link HairpinMetrics#BOUND_PADDING_SS} as a distance from the letter's
 * advance box on each side.
 */
class HairpinEndpointsTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    /**
     * The wedge covers three notes, because hairpins of one kind on neighboring notes merge: over two
     * notes, no wedge can meet a hairpin at each end.
     */
    private static final class FixtureLine {
        static final int MEETING_BEFORE_INDEX = 0;
        static final int BEFORE_ANCHOR_INDEX = 1;
        static final int ANCHOR_INDEX = 2;
        static final int END_INDEX = 4;
        static final int AFTER_END_INDEX = 5;
        static final int MEETING_AFTER_INDEX = 6;
        static final int LENGTH = MEETING_AFTER_INDEX + 1;
    }

    /** A column pitch that leaves the wedge longer than its minimum length, whatever places its tips. */
    private static final double WIDE_PITCH_SS = 4 * HairpinMetrics.MINIMUM_LENGTH_SS;

    /**
     * Shorter than the minimum length, and longer than half of it, because a wedge that its own notes
     * place is never as short as that: its right tip stands at the right edge of the last notehead.
     */
    private static final double SHORT_WEDGE_SS = 0.75 * HairpinMetrics.MINIMUM_LENGTH_SS;

    /**
     * A column pitch so narrow that the distance from the anchor to the element after the end is less
     * than the clearance a dynamic keeps from a wedge's right tip, so a dynamic on or just after the
     * end puts that tip left of the anchor column.
     */
    private static final double CROWDED_PITCH_SS = HairpinMetrics.BOUND_PADDING_SS / 4;

    private static final double TOLERANCE_SS = 1.0e-9;

    /** What can sit beside the wedge and place one of its tips. */
    private sealed interface Neighbor {}

    private enum DynamicNeighbor implements Neighbor {
        DYNAMIC_ON_ANCHOR(FixtureLine.ANCHOR_INDEX),
        DYNAMIC_BEFORE_ANCHOR(FixtureLine.BEFORE_ANCHOR_INDEX),
        DYNAMIC_ON_END(FixtureLine.END_INDEX),
        DYNAMIC_AFTER_END(FixtureLine.AFTER_END_INDEX);

        private final int elementIndex;

        DynamicNeighbor(int elementIndex) {
            this.elementIndex = elementIndex;
        }
    }

    private enum HairpinNeighbor implements Neighbor {
        HAIRPIN_ENDING_ON_ANCHOR(FixtureLine.MEETING_BEFORE_INDEX, FixtureLine.ANCHOR_INDEX),
        HAIRPIN_ANCHORED_ON_END(FixtureLine.END_INDEX, FixtureLine.MEETING_AFTER_INDEX);

        private final ElementRange range;

        HairpinNeighbor(int anchorIndex, int endIndex) {
            range = new ElementRange(anchorIndex, endIndex);
        }
    }

    /** The wedge and the columns of its line, placed at a fixed pitch. */
    private record Fixture(Hairpin wedge, LineColumns columns) {

        Footprint footprint() {
            return HairpinEndpoints.footprint(wedge, columns);
        }

        LineColumns.SpanColumns spanColumns() {
            return columns.spanColumns(wedge);
        }

        /** The point that the glyph of {@code dynamic} is drawn from, which is the left edge of its advance box. */
        double glyphOriginXSs(DynamicNeighbor dynamic) {
            var geometry = DynamicGeometry.on(columns.line().getElement(dynamic.elementIndex));
            assertThat(geometry).isNotNull();

            return geometry.footprint(columns).xSs() - geometry.inkSs().leftSs();
        }

        double columnXSs(int elementIndex) {
            return columns.columns().get(elementIndex).getXSs();
        }

        /** The same fixture, its notes nudged from where spacing put them until they stand at {@code pitchSs}. */
        Fixture movedByHandTo(double pitchSs) {
            for (var index = 0; index < FixtureLine.LENGTH; index++) {
                var column = columns.columns().get(index);
                column.setNudgeSs(index * pitchSs - column.getSpacedXSs());
            }

            return this;
        }
    }

    private static Fixture fixtureOf(Set<Neighbor> present, double pitchSs) {
        return fixtureOf(present, DynamicAttachment.DynamicType.FORTE, pitchSs);
    }

    /**
     * @param type the type of every dynamic in {@code present}
     */
    private static Fixture fixtureOf(Set<Neighbor> present, DynamicAttachment.DynamicType type, double pitchSs) {
        var song = songOfQuavers(FixtureLine.LENGTH);
        var line = song.getLine(FIRST_LINE);

        song.withModification(() -> {
            for (var dynamic : DynamicNeighbor.values()) {
                if (present.contains(dynamic)) {
                    attachDynamic(line, dynamic.elementIndex, type);
                }
            }
        });

        for (var hairpin : HairpinNeighbor.values()) {
            if (present.contains(hairpin)) {
                addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.DIMINUENDO, hairpin.range));
            }
        }

        var wedgeRange = new ElementRange(FixtureLine.ANCHOR_INDEX, FixtureLine.END_INDEX);
        var wedge = addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, wedgeRange));

        var columns = LineLayouts.columnsOf(line);

        for (var index = 0; index < FixtureLine.LENGTH; index++) {
            columns.require(line.getElement(index)).setSpacedXSs(index * pitchSs);
        }

        return new Fixture(wedge, columns);
    }

    private static void attachDynamic(Line line, int index, DynamicAttachment.DynamicType type) {
        line.write(line.getElement(index), new ElementWrite.PutAttachment(new DynamicAttachment(type)));
    }

    private static Footprint footprintWith(Set<Neighbor> present) {
        return fixtureOf(present, WIDE_PITCH_SS).footprint();
    }

    /**
     * The three rules that can place one tip, in precedence order, and how to read the tip.
     *
     * @param description   the tip, as the test's display name
     * @param onBound       the dynamic on the bound itself
     * @param meeting       the hairpin that meets the wedge on the bound
     * @param outsideBound  the dynamic on the element outside the bound
     * @param tip           reads this tip from the wedge's footprint
     * @param end           the end of the wedge that this tip is
     * @param boundColumn   reads the column of the bound this tip belongs to
     */
    private record TipRules(
        String description,
        DynamicNeighbor onBound,
        HairpinNeighbor meeting,
        DynamicNeighbor outsideBound,
        ToDoubleFunction<Footprint> tip,
        SpanEnd end,
        Function<LineColumns.SpanColumns, ElementColumn> boundColumn
    ) {}

    static Stream<TipRules> tipRules() {
        return Stream.of(
            new TipRules("the left tip",
                DynamicNeighbor.DYNAMIC_ON_ANCHOR, HairpinNeighbor.HAIRPIN_ENDING_ON_ANCHOR,
                DynamicNeighbor.DYNAMIC_BEFORE_ANCHOR,
                Footprint::xSs, SpanEnd.LEFT, LineColumns.SpanColumns::anchorColumn),
            new TipRules("the right tip",
                DynamicNeighbor.DYNAMIC_ON_END, HairpinNeighbor.HAIRPIN_ANCHORED_ON_END,
                DynamicNeighbor.DYNAMIC_AFTER_END,
                Footprint::rightXSs, SpanEnd.RIGHT, LineColumns.SpanColumns::endColumn)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tipRules")
    void testTheTipTakesTheFirstRuleThatApplies(TipRules rules) {
        var onBoundOnly = rules.tip().applyAsDouble(footprintWith(Set.of(rules.onBound())));
        var meetingOnly = rules.tip().applyAsDouble(footprintWith(Set.of(rules.meeting())));
        var outsideOnly = rules.tip().applyAsDouble(footprintWith(Set.of(rules.outsideBound())));
        var withAll = rules.tip().applyAsDouble(
            footprintWith(Set.of(rules.onBound(), rules.meeting(), rules.outsideBound())));
        var meetingAndOutside = rules.tip().applyAsDouble(
            footprintWith(Set.of(rules.meeting(), rules.outsideBound())));

        assertThat(Stream.of(onBoundOnly, meetingOnly, outsideOnly))
            .as("each rule alone puts the tip in its own place, so the winner can be told apart")
            .doesNotHaveDuplicates();
        assertThat(withAll).isCloseTo(onBoundOnly, within(TOLERANCE_SS));
        assertThat(meetingAndOutside).isCloseTo(meetingOnly, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tipRules")
    void testAMeetingHairpinStopsTheTipTheBackToBackPaddingFromTheNoteheadCenter(TipRules rules) {
        var fixture = fixtureOf(Set.of(rules.meeting()), WIDE_PITCH_SS);
        var center = rules.boundColumn().apply(fixture.spanColumns()).getNoteheadCenterXSs();
        var tip = rules.tip().applyAsDouble(fixture.footprint());

        assertThat(rules.end().inwardSign() * (tip - center))
            .isCloseTo(HairpinMetrics.BACK_TO_BACK_PADDING_SS, within(TOLERANCE_SS));
    }

    /** One tip, the dynamic that places it, and the type of that dynamic. */
    private record DynamicTipCase(TipRules rules, DynamicNeighbor dynamic, DynamicAttachment.DynamicType type) {

        @Override
        public String toString() {
            return rules.description() + ", " + dynamic + ", " + type;
        }
    }

    static Stream<DynamicTipCase> dynamicTipCases() {
        return tipRules().flatMap(rules ->
            Stream.of(rules.onBound(), rules.outsideBound()).flatMap(dynamic ->
                Stream.of(DynamicAttachment.DynamicType.values()).map(type ->
                    new DynamicTipCase(rules, dynamic, type))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dynamicTipCases")
    void testTheTipClearsTheAdvanceBoxOfADynamicByTheBoundPadding(DynamicTipCase testCase) {
        var rules = testCase.rules();
        var type = testCase.type();
        var fixture = fixtureOf(Set.of(testCase.dynamic()), type, WIDE_PITCH_SS);
        var glyphOriginXSs = fixture.glyphOriginXSs(testCase.dynamic());
        var facingEdgeXSs = switch (rules.end()) {
            case LEFT -> glyphOriginXSs + SMuFLMetadata.advanceWidthSs(type.getGlyph());
            case RIGHT -> glyphOriginXSs;
        };
        var tip = rules.tip().applyAsDouble(fixture.footprint());

        assertThat(rules.end().inwardSign() * (tip - facingEdgeXSs))
            .isCloseTo(HairpinMetrics.BOUND_PADDING_SS, within(TOLERANCE_SS));
    }

    @Test
    void testABareWedgeRunsFromTheAnchorsOriginToTheEndNoteheadsRightEdge() {
        var fixture = fixtureOf(Set.of(), WIDE_PITCH_SS);
        var spanColumns = fixture.spanColumns();
        var footprint = fixture.footprint();

        assertThat(footprint.xSs()).isCloseTo(spanColumns.anchorColumn().getXSs(), within(TOLERANCE_SS));
        assertThat(footprint.rightXSs()).isCloseTo(
            spanColumns.endColumn().getXSs() + spanColumns.endColumn().getNoteheadWidthSs(), within(TOLERANCE_SS));
    }

    /**
     * What places one tip.
     *
     * @param description  the tip and what places it, for the display name of a test
     * @param neighbors    what sits beside the wedge at this tip; empty when its own note places it
     * @param elementIndex the element whose column the tip is measured from
     */
    private record TipPlacement(String description, Set<Neighbor> neighbors, int elementIndex) {}

    /** Each rule at the left tip. */
    private static Stream<TipPlacement> leftTipPlacements() {
        return Stream.of(
            new TipPlacement("a dynamic on the first note",
                Set.of(DynamicNeighbor.DYNAMIC_ON_ANCHOR), FixtureLine.ANCHOR_INDEX),
            new TipPlacement("a hairpin that ends on the first note",
                Set.of(HairpinNeighbor.HAIRPIN_ENDING_ON_ANCHOR), FixtureLine.ANCHOR_INDEX),
            new TipPlacement("a dynamic before the first note",
                Set.of(DynamicNeighbor.DYNAMIC_BEFORE_ANCHOR), FixtureLine.BEFORE_ANCHOR_INDEX),
            new TipPlacement("the first note",
                Set.of(), FixtureLine.ANCHOR_INDEX)
        );
    }

    /** Each rule by which a text dynamic places the right tip. */
    private static Stream<TipPlacement> rightTipsPlacedByADynamic() {
        return Stream.of(
            new TipPlacement("a dynamic on the last note",
                Set.of(DynamicNeighbor.DYNAMIC_ON_END), FixtureLine.END_INDEX),
            new TipPlacement("a dynamic after the last note",
                Set.of(DynamicNeighbor.DYNAMIC_AFTER_END), FixtureLine.AFTER_END_INDEX)
        );
    }

    /** Each rule by which a note places the right tip. */
    private static Stream<TipPlacement> rightTipsPlacedByANote() {
        return Stream.of(
            new TipPlacement("a hairpin that starts on the last note",
                Set.of(HairpinNeighbor.HAIRPIN_ANCHORED_ON_END), FixtureLine.END_INDEX),
            new TipPlacement("the last note",
                Set.of(), FixtureLine.END_INDEX)
        );
    }

    /** What places each tip of one wedge. */
    private record Arrangement(TipPlacement left, TipPlacement right) {

        Fixture atPitch(double pitchSs) {
            var present = new HashSet<>(left.neighbors());
            present.addAll(right.neighbors());

            return fixtureOf(present, pitchSs);
        }

        Fixture wide() {
            return atPitch(WIDE_PITCH_SS);
        }

        /** The column pitch at which the wedge is {@link #SHORT_WEDGE_SS} long between its tips. */
        double shortPitchSs() {
            var excessSs = wide().footprint().widthSs() - SHORT_WEDGE_SS;

            return WIDE_PITCH_SS - excessSs / (right.elementIndex() - left.elementIndex());
        }

        /** From the column of the element that places the left tip. */
        double leftTipOffsetSs(Fixture fixture) {
            return fixture.footprint().xSs() - fixture.columnXSs(left.elementIndex());
        }

        /** From the column of the element that places the right tip. */
        double rightTipOffsetSs(Fixture fixture) {
            return fixture.footprint().rightXSs() - fixture.columnXSs(right.elementIndex());
        }

        @Override
        public String toString() {
            return left.description() + ", and " + right.description();
        }
    }

    private static Stream<Arrangement> arrangementsWith(Supplier<Stream<TipPlacement>> rightTips) {
        return leftTipPlacements().flatMap(left -> rightTips.get().map(right -> new Arrangement(left, right)));
    }

    static Stream<Arrangement> arrangements() {
        return Stream.concat(
            arrangementsWith(HairpinEndpointsTest::rightTipsPlacedByADynamic),
            arrangementsWithANotePlacedRightTip());
    }

    static Stream<Arrangement> arrangementsWithANotePlacedRightTip() {
        return arrangementsWith(HairpinEndpointsTest::rightTipsPlacedByANote);
    }

    static Stream<Arrangement> arrangementsWithADynamicPlacedRightTip() {
        return arrangementsWith(HairpinEndpointsTest::rightTipsPlacedByADynamic);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arrangements")
    void testBothTipsKeepTheirPlacesOnAWedgeThatSpacingLeftShort(Arrangement arrangement) {
        var wide = arrangement.wide();
        var fixture = arrangement.atPitch(arrangement.shortPitchSs());

        assertThat(arrangement.leftTipOffsetSs(fixture))
            .isCloseTo(arrangement.leftTipOffsetSs(wide), within(TOLERANCE_SS));
        assertThat(arrangement.rightTipOffsetSs(fixture))
            .isCloseTo(arrangement.rightTipOffsetSs(wide), within(TOLERANCE_SS));
        assertThat(fixture.footprint().widthSs()).isCloseTo(SHORT_WEDGE_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arrangementsWithANotePlacedRightTip")
    void testNotesMovedTogetherByHandLeaveTheWedgeAtItsMinimumLength(Arrangement arrangement) {
        var fixture = arrangement.wide().movedByHandTo(arrangement.shortPitchSs());

        assertThat(arrangement.leftTipOffsetSs(fixture))
            .isCloseTo(arrangement.leftTipOffsetSs(arrangement.wide()), within(TOLERANCE_SS));
        assertThat(fixture.footprint().widthSs())
            .isCloseTo(HairpinMetrics.MINIMUM_LENGTH_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arrangementsWithANotePlacedRightTip")
    void testAWedgeThatSpacingLeftShortKeepsThatLengthWhenItsNotesAreMovedTogetherByHand(Arrangement arrangement) {
        var shortPitchSs = arrangement.shortPitchSs();
        var fixture = arrangement.atPitch(shortPitchSs).movedByHandTo(shortPitchSs / 2);

        assertThat(arrangement.leftTipOffsetSs(fixture))
            .isCloseTo(arrangement.leftTipOffsetSs(arrangement.wide()), within(TOLERANCE_SS));
        assertThat(fixture.footprint().widthSs()).isCloseTo(SHORT_WEDGE_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arrangementsWithADynamicPlacedRightTip")
    void testARightTipPlacedByADynamicKeepsItsPlaceWhenNotesAreMovedTogetherByHand(Arrangement arrangement) {
        var fixture = arrangement.wide().movedByHandTo(arrangement.shortPitchSs());

        assertThat(arrangement.rightTipOffsetSs(fixture))
            .isCloseTo(arrangement.rightTipOffsetSs(arrangement.wide()), within(TOLERANCE_SS));
        assertThat(fixture.footprint().widthSs()).isLessThan(HairpinMetrics.MINIMUM_LENGTH_SS);
    }

    /** The dynamics that can place the right tip: on the end element, and just after it. */
    static Stream<DynamicNeighbor> rightTipDynamics() {
        return Stream.of(DynamicNeighbor.DYNAMIC_ON_END, DynamicNeighbor.DYNAMIC_AFTER_END);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rightTipDynamics")
    void testARightTipLeftOfTheLeftTipMovesOntoIt(DynamicNeighbor dynamic) {
        var fixture = fixtureOf(Set.of(dynamic), CROWDED_PITCH_SS);
        var footprint = fixture.footprint();

        assertThat(footprint.xSs())
            .isCloseTo(fixture.spanColumns().anchorColumn().getXSs(), within(TOLERANCE_SS));
        assertThat(footprint.widthSs()).isCloseTo(0.0, within(TOLERANCE_SS));
    }
}
