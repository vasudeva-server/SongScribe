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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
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
 * Where {@link HairpinEndpoints#compute} puts the two tips of a wedge. Each tip takes the first
 * rule that applies, in this order: a text dynamic on the bound itself, a hairpin that meets this
 * one on that column, a text dynamic on the element outside the bound, and otherwise the
 * column's own edge. A wedge is at least {@link HairpinMetrics#MINIMUM_LENGTH_SS} long, except
 * that a right tip a dynamic placed is never lengthened: it moves only when it falls left of the
 * left tip, and then onto it.
 *
 * <p>Every column here has the same width and the same distance from the one before it, so a
 * tip's X says which rule placed it. An expectation compares the tip to the tip another
 * arrangement gives, or to the column, and never restates the formula of a tip. The two paddings
 * of the contract are checked as distances: {@link HairpinMetrics#BACK_TO_BACK_PADDING_SS} from a
 * notehead center, and {@link HairpinMetrics#BOUND_PADDING_SS} from each side of a dynamic's
 * advance width.
 */
class HairpinEndpointsTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final class FixtureLine {
        static final int MEETING_BEFORE_INDEX = 0;
        static final int BEFORE_ANCHOR_INDEX = 1;
        static final int ANCHOR_INDEX = 2;
        static final int END_INDEX = 3;
        static final int AFTER_END_INDEX = 4;
        static final int MEETING_AFTER_INDEX = 5;
        static final int LENGTH = MEETING_AFTER_INDEX + 1;
    }

    private static final class AdjacentLine {
        static final int ANCHOR_INDEX = 0;
        static final int END_INDEX = 1;
        static final int LENGTH = END_INDEX + 1;
    }

    /** A column pitch that leaves the wedge longer than its minimum length. */
    private static final double WIDE_PITCH_SS = 2 * HairpinMetrics.MINIMUM_LENGTH_SS;

    /** A column pitch that leaves the wedge shorter than its minimum length. */
    private static final double SHORT_PITCH_SS = HairpinMetrics.MINIMUM_LENGTH_SS / 4;

    /**
     * A column pitch narrower than the clearance a dynamic keeps from a wedge's right tip, so a
     * dynamic on or just after the end puts that tip left of the anchor column.
     */
    private static final double CROWDED_PITCH_SS = HairpinMetrics.BOUND_PADDING_SS / 4;

    private static final double TOLERANCE_SS = 1.0e-9;

    /** What can sit beside the wedge and place one of its tips. */
    private enum Neighbor {
        DYNAMIC_ON_ANCHOR,
        HAIRPIN_ENDING_ON_ANCHOR,
        DYNAMIC_BEFORE_ANCHOR,
        DYNAMIC_ON_END,
        HAIRPIN_ANCHORED_ON_END,
        DYNAMIC_AFTER_END
    }

    private static final DynamicAttachment.DynamicType DYNAMIC_TYPE = DynamicAttachment.DynamicType.FORTE;

    /** The element that carries the dynamic of each neighbor that is one. */
    private static final Map<Neighbor, Integer> DYNAMIC_INDICES = Map.of(
        Neighbor.DYNAMIC_ON_ANCHOR, FixtureLine.ANCHOR_INDEX,
        Neighbor.DYNAMIC_BEFORE_ANCHOR, FixtureLine.BEFORE_ANCHOR_INDEX,
        Neighbor.DYNAMIC_ON_END, FixtureLine.END_INDEX,
        Neighbor.DYNAMIC_AFTER_END, FixtureLine.AFTER_END_INDEX
    );

    /** The wedge and the columns of its line, placed at a fixed pitch. */
    private record Fixture(Hairpin wedge, LineColumns columns) {

        Footprint footprint() {
            return HairpinEndpoints.compute(wedge, columns);
        }

        LineColumns.SpanColumns spanColumns() {
            return columns.spanColumns(wedge);
        }

        double dynamicColumnXSs(Neighbor dynamic) {
            return columns.require(columns.line().getElement(dynamicIndex(dynamic))).getXSs();
        }
    }

    private static int dynamicIndex(Neighbor dynamic) {
        var index = DYNAMIC_INDICES.get(dynamic);

        if (index == null) {
            throw new IllegalArgumentException(dynamic + " is not a dynamic");
        }

        return index;
    }

    private static Fixture fixtureOf(Set<Neighbor> present, double pitchSs) {
        var song = songOfQuavers(FixtureLine.LENGTH);
        var line = song.getLine(FIRST_LINE);

        song.withModification(() -> DYNAMIC_INDICES.forEach((neighbor, index) -> {
            if (present.contains(neighbor)) {
                attachDynamic(line, index);
            }
        }));

        if (present.contains(Neighbor.HAIRPIN_ENDING_ON_ANCHOR)) {
            var endingOnAnchor = new ElementRange(FixtureLine.MEETING_BEFORE_INDEX, FixtureLine.ANCHOR_INDEX);
            addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.DIMINUENDO, endingOnAnchor));
        }

        if (present.contains(Neighbor.HAIRPIN_ANCHORED_ON_END)) {
            var anchoredOnEnd = new ElementRange(FixtureLine.END_INDEX, FixtureLine.MEETING_AFTER_INDEX);
            addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.DIMINUENDO, anchoredOnEnd));
        }

        var wedgeRange = new ElementRange(FixtureLine.ANCHOR_INDEX, FixtureLine.END_INDEX);
        var wedge = addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, wedgeRange));

        var columns = LineLayouts.columnsOf(line);

        for (var index = 0; index < FixtureLine.LENGTH; index++) {
            columns.require(line.getElement(index)).setXSs(index * pitchSs);
        }

        return new Fixture(wedge, columns);
    }

    private static void attachDynamic(Line line, int index) {
        line.write(line.getElement(index), new ElementWrite.PutAttachment(new DynamicAttachment(DYNAMIC_TYPE)));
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
     * @param towardWedge   {@code 1} when moving the tip toward the wedge is moving it right,
     *                      {@code -1} when it is moving it left
     * @param boundColumn   reads the column of the bound this tip belongs to
     */
    private record TipRules(
        String description,
        Neighbor onBound,
        Neighbor meeting,
        Neighbor outsideBound,
        ToDoubleFunction<Footprint> tip,
        int towardWedge,
        Function<LineColumns.SpanColumns, ElementColumn> boundColumn
    ) {}

    static Stream<TipRules> tipRules() {
        return Stream.of(
            new TipRules("the left tip",
                Neighbor.DYNAMIC_ON_ANCHOR, Neighbor.HAIRPIN_ENDING_ON_ANCHOR, Neighbor.DYNAMIC_BEFORE_ANCHOR,
                Footprint::xSs, 1, LineColumns.SpanColumns::anchorColumn),
            new TipRules("the right tip",
                Neighbor.DYNAMIC_ON_END, Neighbor.HAIRPIN_ANCHORED_ON_END, Neighbor.DYNAMIC_AFTER_END,
                Footprint::rightXSs, -1, LineColumns.SpanColumns::endColumn)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tipRules")
    void testTheTipTakesTheFirstRuleThatApplies(TipRules rules) {
        var onBoundOnly = rules.tip().applyAsDouble(footprintWith(EnumSet.of(rules.onBound())));
        var meetingOnly = rules.tip().applyAsDouble(footprintWith(EnumSet.of(rules.meeting())));
        var outsideOnly = rules.tip().applyAsDouble(footprintWith(EnumSet.of(rules.outsideBound())));
        var withAll = rules.tip().applyAsDouble(
            footprintWith(EnumSet.of(rules.onBound(), rules.meeting(), rules.outsideBound())));
        var meetingAndOutside = rules.tip().applyAsDouble(
            footprintWith(EnumSet.of(rules.meeting(), rules.outsideBound())));

        assertThat(Stream.of(onBoundOnly, meetingOnly, outsideOnly))
            .as("each rule alone puts the tip in its own place, so the winner can be told apart")
            .doesNotHaveDuplicates();
        assertThat(withAll).isCloseTo(onBoundOnly, within(TOLERANCE_SS));
        assertThat(meetingAndOutside).isCloseTo(meetingOnly, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tipRules")
    void testAMeetingHairpinStopsTheTipTheBackToBackPaddingFromTheNoteheadCenter(TipRules rules) {
        var fixture = fixtureOf(EnumSet.of(rules.meeting()), WIDE_PITCH_SS);
        var center = rules.boundColumn().apply(fixture.spanColumns()).getNoteheadCenterXSs();
        var tip = rules.tip().applyAsDouble(fixture.footprint());

        assertThat(rules.towardWedge() * (tip - center))
            .isCloseTo(HairpinMetrics.BACK_TO_BACK_PADDING_SS, within(TOLERANCE_SS));
    }

    /** The same dynamic placing each tip in turn, at the same position relative to the wedge. */
    private record DynamicPair(String description, Neighbor atLeftTip, Neighbor atRightTip) {}

    static Stream<DynamicPair> dynamicPairs() {
        return Stream.of(
            new DynamicPair("on the bound", Neighbor.DYNAMIC_ON_ANCHOR, Neighbor.DYNAMIC_ON_END),
            new DynamicPair("outside the bound", Neighbor.DYNAMIC_BEFORE_ANCHOR, Neighbor.DYNAMIC_AFTER_END)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dynamicPairs")
    void testTheTipsClearADynamicByTheBoundPaddingOnBothSidesOfItsAdvanceWidth(DynamicPair pair) {
        var leftFixture = fixtureOf(EnumSet.of(pair.atLeftTip()), WIDE_PITCH_SS);
        var rightFixture = fixtureOf(EnumSet.of(pair.atRightTip()), WIDE_PITCH_SS);

        var leftDistance = leftFixture.footprint().xSs()
            - leftFixture.dynamicColumnXSs(pair.atLeftTip());
        var rightDistance = rightFixture.footprint().rightXSs()
            - rightFixture.dynamicColumnXSs(pair.atRightTip());

        assertThat(leftDistance - rightDistance).isCloseTo(
            SMuFLMetadata.advanceWidthSs(DYNAMIC_TYPE.getGlyph()) + 2 * HairpinMetrics.BOUND_PADDING_SS,
            within(TOLERANCE_SS));
    }

    @Test
    void testABareWedgeRunsFromTheAnchorsOriginToTheEndNoteheadsRightEdge() {
        var fixture = fixtureOf(EnumSet.noneOf(Neighbor.class), WIDE_PITCH_SS);
        var spanColumns = fixture.spanColumns();
        var footprint = fixture.footprint();

        assertThat(footprint.xSs()).isCloseTo(spanColumns.anchorColumn().getXSs(), within(TOLERANCE_SS));
        assertThat(footprint.rightXSs()).isCloseTo(
            spanColumns.endColumn().getXSs() + spanColumns.endColumn().getNoteheadWidthSs(), within(TOLERANCE_SS));
    }

    /** The arrangements in which no dynamic places the right tip, and the anchor places the left. */
    static Stream<Set<Neighbor>> arrangementsWithANotePlacedRightTip() {
        return Stream.of(
            EnumSet.noneOf(Neighbor.class),
            EnumSet.of(Neighbor.DYNAMIC_ON_ANCHOR),
            EnumSet.of(Neighbor.HAIRPIN_ENDING_ON_ANCHOR),
            EnumSet.of(Neighbor.HAIRPIN_ANCHORED_ON_END)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arrangementsWithANotePlacedRightTip")
    void testAShortWedgeIsExtendedRightwardToTheMinimumLength(Set<Neighbor> present) {
        var wide = fixtureOf(present, WIDE_PITCH_SS);
        var fixture = fixtureOf(present, SHORT_PITCH_SS);
        var footprint = fixture.footprint();

        assertThat(footprint.xSs() - fixture.spanColumns().anchorColumn().getXSs()).isCloseTo(
            wide.footprint().xSs() - wide.spanColumns().anchorColumn().getXSs(), within(TOLERANCE_SS));
        assertThat(footprint.widthSs()).isCloseTo(HairpinMetrics.MINIMUM_LENGTH_SS, within(TOLERANCE_SS));
    }

    /** The dynamics that can place the right tip: on the end element, and just after it. */
    static Stream<Neighbor> rightTipDynamics() {
        return Stream.of(Neighbor.DYNAMIC_ON_END, Neighbor.DYNAMIC_AFTER_END);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rightTipDynamics")
    void testARightTipPlacedByADynamicKeepsItsPlaceOnAShortWedge(Neighbor dynamic) {
        var wide = fixtureOf(EnumSet.of(dynamic), WIDE_PITCH_SS);
        var offsetSs = wide.footprint().rightXSs() - wide.dynamicColumnXSs(dynamic);
        var columnsFromAnchor = dynamicIndex(dynamic) - FixtureLine.ANCHOR_INDEX;
        var shortWidthSs = HairpinMetrics.MINIMUM_LENGTH_SS / 2;

        var fixture = fixtureOf(EnumSet.of(dynamic), (shortWidthSs - offsetSs) / columnsFromAnchor);
        var footprint = fixture.footprint();

        assertThat(footprint.rightXSs() - fixture.dynamicColumnXSs(dynamic))
            .isCloseTo(offsetSs, within(TOLERANCE_SS));
        assertThat(footprint.widthSs()).isCloseTo(shortWidthSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rightTipDynamics")
    void testARightTipPlacedByADynamicIsNotExtendedAndCollapsesOntoTheLeftTip(Neighbor dynamic) {
        var fixture = fixtureOf(EnumSet.of(dynamic), CROWDED_PITCH_SS);
        var footprint = fixture.footprint();

        assertThat(footprint.xSs())
            .isCloseTo(fixture.spanColumns().anchorColumn().getXSs(), within(TOLERANCE_SS));
        assertThat(footprint.widthSs())
            .as("the dynamic's clearance puts the right tip left of the left tip, and the wedge "
                + "collapses to nothing rather than being lengthened to the minimum")
            .isCloseTo(0.0, within(TOLERANCE_SS));
    }

    /** A line of two notes under one wedge, with text dynamics on the named notes. */
    private record AdjacentCase(String description, List<Integer> dynamicIndices) {}

    private record WedgedLine(Line line, Hairpin wedge) {}

    static Stream<AdjacentCase> adjacentCases() {
        return Stream.of(
            new AdjacentCase("no dynamic", List.of()),
            new AdjacentCase("a dynamic on the anchor", List.of(AdjacentLine.ANCHOR_INDEX)),
            new AdjacentCase("a dynamic on the end", List.of(AdjacentLine.END_INDEX)),
            new AdjacentCase("a dynamic on each", List.of(AdjacentLine.ANCHOR_INDEX, AdjacentLine.END_INDEX))
        );
    }

    private static WedgedLine wedgedLine(List<Integer> dynamicIndices) {
        var song = songOfQuavers(AdjacentLine.LENGTH);
        var line = song.getLine(FIRST_LINE);

        song.withModification(() -> dynamicIndices.forEach(index -> attachDynamic(line, index)));

        var range = new ElementRange(AdjacentLine.ANCHOR_INDEX, AdjacentLine.END_INDEX);

        return new WedgedLine(line, addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, range)));
    }

    /**
     * Horizontal spacing and {@link HairpinEndpoints#compute} together: however far a line is
     * compressed, a wedge over two adjacent notes keeps {@link HairpinMetrics#MINIMUM_LENGTH_SS}.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("adjacentCases")
    void testACompressedLineKeepsAWedgeOverAdjacentNotesAtTheMinimumLength(AdjacentCase testCase) {
        var wedged = LineLayouts.atOverfullWidth(() -> wedgedLine(testCase.dynamicIndices()));
        var layout = LineLayouts.layOut(wedged.line());

        assertThat(layout.overflowsStaffWidth()).as("every gap is at its narrowest").isTrue();
        assertThat(layout.decorationLayouts().requireDecorationLayout(wedged.wedge()).widthSs())
            .isGreaterThanOrEqualTo(HairpinMetrics.MINIMUM_LENGTH_SS - TOLERANCE_SS);
    }
}
