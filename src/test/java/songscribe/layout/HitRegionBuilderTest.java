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
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.DocumentScale;
import songscribe.dom.ElementWrite;
import songscribe.dom.SpanFactory;
import songscribe.dom.Stem;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StemMetrics;
import songscribe.hit.HitTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;

class HitRegionBuilderTest extends UnitTest {

    /** Below the middle line, where a stem points up. The same distance above it, a stem points down. */
    private static final int UP_STEM_POSITION = 3;

    /** Below the staff. The same distance above the middle line is above the staff. */
    private static final int BELOW_STAFF_POSITION = 6;

    /** Less than half the width of a stem. */
    private static final double BESIDE_EDGE_SS = 0.01;

    private static final double REGION_MARGIN_SS =
        DocumentScale.toSs(HitRegionBuilder.INCLUSIVE_EDGE_MARGIN).value();

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testABeamIsHitFromTheOuterEdgeOfItsFirstStemToThatOfItsLast(Direction direction) {
        var staffPosition = direction.isUp() ? UP_STEM_POSITION : -UP_STEM_POSITION;
        var first = quaver(staffPosition, Stem.AUTO);
        var last = quaver(staffPosition, Stem.AUTO);
        var line = SpanFactory.beamedSong(List.of(first, last)).getLine(0);
        var beam = line.spanRegistry().findBeamAt(0);

        assertThat(beam).as("the notes are beamed").isNotNull();

        var layout = LineLayouts.layOut(line);
        var beamLayout = layout.requireBeamLayout(beam);

        assertThat(beamLayout.direction()).isEqualTo(direction);

        var columns = layout.lineColumns();
        var firstStemLeftXSs = columns.stemCenterXSs(first, direction) - StemMetrics.halfWidthSs();
        var lastStemRightXSs = columns.stemCenterXSs(last, direction) + StemMetrics.halfWidthSs();
        var target = new HitTarget.Beam(beam);

        assertThat(hitOnBeam(layout, beamLayout, firstStemLeftXSs + BESIDE_EDGE_SS))
            .as("just inside the left edge of the first stem")
            .isEqualTo(target);
        assertThat(hitOnBeam(layout, beamLayout, firstStemLeftXSs - BESIDE_EDGE_SS))
            .as("just outside the left edge of the first stem")
            .isNotEqualTo(target);
        assertThat(hitOnBeam(layout, beamLayout, lastStemRightXSs - BESIDE_EDGE_SS))
            .as("just inside the right edge of the last stem")
            .isEqualTo(target);
        assertThat(hitOnBeam(layout, beamLayout, lastStemRightXSs + REGION_MARGIN_SS + BESIDE_EDGE_SS))
            .as("just outside the right edge of the last stem")
            .isNotEqualTo(target);
    }

    static Stream<Arguments> articulationsAndStems() {
        return Stream.of(ArticulationType.values())
            .flatMap(type -> Stream.of(Direction.values()).map(stem -> arguments(type, stem)));
    }

    @ParameterizedTest(name = "{0}, stem {1}")
    @MethodSource("articulationsAndStems")
    void testAnArticulationIsHitInTheGapToItsNoteAndNotPastItsFarEdge(ArticulationType type, Direction stem) {
        // Outside the staff on the side of the articulation, so that the note and not the staff is what
        // the articulation stands clear of.
        var note = note(stem.isUp() ? BELOW_STAFF_POSITION : -BELOW_STAFF_POSITION, new Stem.Forced(stem));
        var articulation = new Articulation(type);
        ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(articulation));
        var layout = LineLayouts.layOut(buildSong(draft -> draft.append(note)).getLine(0));
        var placed = layout.decorationLayouts().requirePlain(articulation);
        var target = new HitTarget.Articulation(note, type);

        // The articulation stands on the side opposite the stem, so the note is where the stem points.
        var isNoteAbove = stem.isUp();
        var nearEdgeYSs = isNoteAbove ? placed.highestYSs() : placed.lowestYSs();
        var farEdgeYSs = isNoteAbove ? placed.lowestYSs() : placed.highestYSs();

        // Past the margin, so that a region that ends at the edge of the mark does not hold the point.
        var pastEdgeSs = REGION_MARGIN_SS + BESIDE_EDGE_SS;
        var centerXSs = placed.xSs() + placed.widthSs() / 2;
        var inGap = new Point2D.Double(centerXSs, nearEdgeYSs + stem.ySign() * pastEdgeSs);
        var pastFarEdge = new Point2D.Double(centerXSs, farEdgeYSs - stem.ySign() * pastEdgeSs);

        assertThat(pastEdgeSs).as("the point is in the gap").isLessThan(placed.clearance().depthSs());
        assertThat(ElementHitGeometry.elementHitRectSs(layout, note).contains(inGap))
            .as("the note holds the point in the gap")
            .isFalse();

        assertThat(hitAt(layout, inGap)).as("in the gap").isEqualTo(target);
        assertThat(hitAt(layout, pastFarEdge)).as("past the far edge").isNotEqualTo(target);
    }

    /** What a click at {@code xSs} finds, halfway through the thickness of a single beam. */
    private static @Nullable HitTarget hitOnBeam(
        LayoutResult layout, LayoutResult.BeamLayout beamLayout, double xSs) {

        // The beam is on the side of its outer edge that the noteheads are on.
        var halfwaySs = -beamLayout.direction().ySign() * BeamMetrics.BEAM_THICKNESS_SS / 2;
        var ySs = beamLayout.line().yAtSs(xSs) + halfwaySs;

        return hitAt(layout, new Point2D.Double(xSs, ySs));
    }

    private static @Nullable HitTarget hitAt(LayoutResult layout, Point2D.Double pointSs) {
        return HitRegionBuilder.build(layout.lineColumns().line(), layout).hitTest(pointSs);
    }
}
