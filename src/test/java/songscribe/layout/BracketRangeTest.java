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

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.engraving.EngravingConstants;
import songscribe.font.InkBounds;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The ink of an ending's two brackets, and the regions they reserve. */
class BracketRangeTest extends UnitTest {

    private static final double TOLERANCE_SS = 1.0e-9;

    /** More than the space that the label's font itself leaves between its number and its period. */
    private static final double FONT_SPACING_TOLERANCE_SS = 0.01;

    /** The stroke width of a bracket's path; its ink reaches half of this past the path. */
    private static final double STROKE_SS = EngravingConstants.VOLTA_BRACKET_SS;

    private static final double HALF_STROKE_SS = STROKE_SS / 2;

    private static final double FIRST_X1_SS = 5.0;

    /** The left edge of the ending's ink, which its regions are relative to. */
    private static final double INK_X_SS = FIRST_X1_SS - HALF_STROKE_SS;

    private static final double SPLIT_X_SS = 10.0;

    private static final double SECOND_X2_SS = 16.0;

    /** How far a leg's ink hangs below the arm's top: the tick height below the arm's path, plus half the arm. */
    private static final double LEG_INK_BOTTOM_SS = HALF_STROKE_SS + EndingBracketGeometry.VOLTA_TICK_HEIGHT_SS;

    /** The regions of a bracket without a closing stroke: arm, left leg, label. */
    private static final int OPEN_REGION_COUNT = 3;

    /** The regions of a bracket with a closing stroke: arm, both legs, label. */
    private static final int CLOSED_REGION_COUNT = 4;

    /**
     * An ending whose second bracket has a closing stroke or not. The first bracket is always closed.
     *
     * @param closure             the closure of the second bracket
     * @param expectedRegionCount the number of regions of the second bracket
     */
    private record RegionCase(String description, BracketRange.Closure closure, int expectedRegionCount) {

        BracketRange.Pair brackets() {
            return new BracketRange.Pair(
                new BracketRange(FIRST_X1_SS, SPLIT_X_SS, BracketRange.Closure.CLOSED),
                new BracketRange(SPLIT_X_SS, SECOND_X2_SS, closure));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("regionCases")
    void testInkIsEquallyWideWithAndWithoutAClosingStroke(RegionCase regionCase) {
        var ink = regionCase.brackets().inkFootprint();

        assertThat(ink.xSs()).as("ink left edge").isCloseTo(INK_X_SS, within(TOLERANCE_SS));
        assertThat(ink.rightXSs()).as("ink right edge")
            .isCloseTo(SECOND_X2_SS + HALF_STROKE_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("regionCases")
    void testEachBracketReservesItsArmLeftLegAndLabelAndOnlyAClosedOneARightLeg(RegionCase regionCase) {
        var brackets = regionCase.brackets();
        var regions = brackets.collisionRegions().all();

        assertThat(regions).hasSize(CLOSED_REGION_COUNT + regionCase.expectedRegionCount());

        for (var slot : BracketRange.Slot.values()) {
            var bracket = brackets.get(slot);

            assertArm(regions, slot, bracket);
            assertLeg(regions, slot + " left leg", bracket.x1Ss() - INK_X_SS - HALF_STROKE_SS);
            assertLabel(regions, slot, bracket);
        }

        assertLeg(regions, "first bracket's right leg", brackets.first().x2Ss() - INK_X_SS - HALF_STROKE_SS);

        var secondRightLegXSs = brackets.second().x2Ss() - INK_X_SS - HALF_STROKE_SS;

        if (regionCase.closure() == BracketRange.Closure.CLOSED) {
            assertLeg(regions, "second bracket's right leg", secondRightLegXSs);
        }
        else {
            assertThat(regions)
                .as("an open bracket has no right leg")
                .noneMatch(region -> Math.abs(region.xOffsetSs() - secondRightLegXSs) < TOLERANCE_SS);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("regionCases")
    void testThePathHasARightLegOnlyWhenClosedAndItsInkEndsAtTheSameX(RegionCase regionCase) {
        var bracket = regionCase.brackets().second();
        var closed = regionCase.closure() == BracketRange.Closure.CLOSED;
        var armEndXSs = closed ? bracket.x2Ss() : bracket.x2Ss() + HALF_STROKE_SS;
        var tickSs = EndingBracketGeometry.VOLTA_TICK_HEIGHT_SS;
        var expected = new ArrayList<>(List.of(
            new Point2D.Double(bracket.x1Ss(), tickSs),
            new Point2D.Double(bracket.x1Ss(), 0),
            new Point2D.Double(armEndXSs, 0)));

        if (closed) {
            expected.add(new Point2D.Double(armEndXSs, tickSs));
        }

        var path = bracket.pathSs();

        assertThat(path).hasSameSizeAs(expected);

        for (var i = 0; i < path.length; i++) {
            assertThat(path[i].getX()).as("X of point %d", i)
                .isCloseTo(expected.get(i).getX(), within(TOLERANCE_SS));
            assertThat(path[i].getY()).as("Y of point %d", i)
                .isCloseTo(expected.get(i).getY(), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest
    @EnumSource(BracketRange.Slot.class)
    void testTheLabelStandsItsInsetRightOfTheLeftLegAndItsOffsetBelowTheArm(BracketRange.Slot slot) {
        var bracket = new BracketRange(FIRST_X1_SS, SPLIT_X_SS, BracketRange.Closure.CLOSED);

        var originSs = bracket.labelOriginSs(slot);

        var inkTopYSs = originSs.getY() - labelInkSs(slot).aboveBaseline();
        assertThat(originSs.getX())
            .isCloseTo(FIRST_X1_SS + EndingBracketGeometry.LABEL_X_INSET_SS, within(TOLERANCE_SS));
        assertThat(inkTopYSs).isCloseTo(EndingBracketGeometry.LABEL_Y_OFFSET_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest
    @EnumSource(BracketRange.Slot.class)
    void testTheInkOfTheNumberAndOfThePeriodStandTheTrackingApart(BracketRange.Slot slot) {
        var glyphs = slot.labelGlyphs();

        var numberInk = glyphs.getGlyphVisualBounds(0).getBounds2D();
        var periodInk = glyphs.getGlyphVisualBounds(1).getBounds2D();

        var trackingSs =
            EndingBracketGeometry.LABEL_TRACKING * EndingBracketGeometry.ENDING_FONT.getSize2D();
        assertThat(periodInk.getMinX() - numberInk.getMaxX())
            .isCloseTo(trackingSs, within(FONT_SPACING_TOLERANCE_SS));
    }

    @Test
    void testRegionCasesCoverEveryClosure() {
        assertThat(regionCases().map(RegionCase::closure))
            .containsExactlyInAnyOrder(BracketRange.Closure.values());
    }

    /** The arm reaches half a stroke past both of the bracket's paths and is one stroke high. */
    private static void assertArm(
        List<CollisionRegion> regions, BracketRange.Slot slot, BracketRange bracket
    ) {
        assertThat(regions).as("%s arm", slot).anySatisfy(region -> {
            assertThat(region.xOffsetSs()).as("left edge")
                .isCloseTo(bracket.x1Ss() - HALF_STROKE_SS - INK_X_SS, within(TOLERANCE_SS));
            assertThat(region.rightXSs()).as("right edge")
                .isCloseTo(bracket.x2Ss() + HALF_STROKE_SS - INK_X_SS, within(TOLERANCE_SS));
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

    /** The ink of the label as it is painted, from the origin of the label. */
    private static InkBounds labelInkSs(BracketRange.Slot slot) {
        var label = switch (slot) {
            case FIRST -> "1.";
            case SECOND -> "2.";
        };

        return TextMeasurement.inkBounds(label, EndingBracketGeometry.ENDING_FONT);
    }

    /** The label's region is the ink of its glyphs, placed at the label's origin. */
    private static void assertLabel(
        List<CollisionRegion> regions, BracketRange.Slot slot, BracketRange bracket
    ) {
        var labelInkSs = labelInkSs(slot);
        var originSs = bracket.labelOriginSs(slot);
        var leftXSs = originSs.getX() + labelInkSs.leftBearing() - INK_X_SS;
        // A region is measured from the top of the arm's ink, half a stroke above the arm's path.
        var topYSs = originSs.getY() - labelInkSs.aboveBaseline() + HALF_STROKE_SS;

        assertThat(regions).as("%s label", slot).anySatisfy(region -> {
            assertThat(region.xOffsetSs()).as("left edge").isCloseTo(leftXSs, within(TOLERANCE_SS));
            assertThat(region.rightXSs()).as("right edge")
                .isCloseTo(leftXSs + labelInkSs.width(), within(TOLERANCE_SS));
            assertThat(region.yOffsetSs()).as("top edge").isCloseTo(topYSs, within(TOLERANCE_SS));
            assertThat(region.bottomYSs()).as("bottom edge")
                .isCloseTo(topYSs + labelInkSs.height(), within(TOLERANCE_SS));
        });
    }

    /** An open bracket has no right leg; a closed one does. */
    static Stream<RegionCase> regionCases() {
        return Stream.of(
            new RegionCase("open bracket", BracketRange.Closure.OPEN, OPEN_REGION_COUNT),
            new RegionCase("closed bracket", BracketRange.Closure.CLOSED, CLOSED_REGION_COUNT));
    }
}
