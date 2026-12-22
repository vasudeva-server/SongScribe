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
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.Stem;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.restOf;

/** The dots of a note or a rest, against the space reserved for them. */
class DotGeometryTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    /** A position on a staff line and the one in the space next to it. */
    private static final int[] STAFF_POSITIONS = {0, 1};

    private static final StaffPosition SPACE_ABOVE_MIDDLE_LINE = new StaffPosition(-1);

    private record Point(double xSs, double yOffsetSs) {}

    private static Stream<ElementType> noteTypes() {
        return Arrays.stream(ElementType.values()).filter(type -> type.newInstance() instanceof NoteElement);
    }


    @ParameterizedTest
    @MethodSource("noteTypes")
    void testNoteDotsClearTheInkAndFillTheReservedSpace(ElementType type) {
        for (var position : STAFF_POSITIONS) {
            for (var direction : Direction.values()) {
                for (var beaming : Beaming.values()) {
                    for (var dots : Dots.values()) {
                        var note = noteOfType(type, position, new Stem.Forced(direction), dots);

                        assertNoteDots(note, beaming, "%s at %d, stem %s, %s, %s"
                            .formatted(type, position, direction, beaming, dots));
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(NoteValue.class)
    void testRestDotsAreAboveTheMiddleLineClearTheGlyphAndFillTheReservedSpace(NoteValue value) {
        for (var dots : Dots.values()) {
            var rest = restOf(value, dots);
            var points = new ArrayList<Point>();
            DotGeometry.forEachDotPosition(rest, (xSs, yOffsetSs) -> points.add(new Point(xSs, yOffsetSs)));

            assertThat(points).as("%s", dots).hasSize(dots.count()).allSatisfy(point -> {
                assertThat(dotLeftSs(point.xSs())).isGreaterThan(rest.getGlyphWidthSs());
                assertThat(rest.seatSp().toSs() + point.yOffsetSs())
                    .isCloseTo(SPACE_ABOVE_MIDDLE_LINE.toSs(), within(TOLERANCE_SS));
            });

            var dotXsSs = points.stream().map(Point::xSs).toList();

            assertThat(DotGeometry.dotsRightExtentSs(rest)).as("%s", dots)
                .isCloseTo(rightExtentSs(rest.getGlyphWidthSs(), dotXsSs), within(TOLERANCE_SS));
        }
    }

    private static void assertNoteDots(NoteElement note, Beaming beaming, String description) {
        var points = new ArrayList<Point>();
        DotGeometry.forEachDotPosition(note, beaming, (xSs, yOffsetSs) -> points.add(new Point(xSs, yOffsetSs)));

        var headRightSs = note.headBBoxSs().rightSs();
        var flagBox = StemGeometry.flagBBoxLocalSs(note, beaming);
        var obstructionRightSs = note.direction().isUp() && flagBox != null
            ? Math.max(headRightSs, flagBox.rightSs())
            : headRightSs;
        var position = note.getStaffPosition();
        var rowSp = position.isOnLine() ? position.value() - 1 : position.value();

        assertThat(points).as(description).hasSize(note.dots().count()).allSatisfy(point -> {
            assertThat(dotLeftSs(point.xSs())).isGreaterThanOrEqualTo(obstructionRightSs);
            assertThat(position.toSs() + point.yOffsetSs())
                .isCloseTo(rowSp * Staff.HALF_SPACE_SS, within(TOLERANCE_SS));
        });

        List<Double> dotXsSs = points.stream().map(Point::xSs).toList();

        assertThat(DotGeometry.dotsRightExtentSs(note, beaming)).as(description)
            .isCloseTo(rightExtentSs(headRightSs, dotXsSs), within(TOLERANCE_SS));
    }

    private static double dotLeftSs(double dotXSs) {
        return dotXSs + SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).leftSs();
    }

    private static double rightExtentSs(double inkRightSs, List<Double> dotXsSs) {
        var dotRightSs = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).rightSs();

        return dotXsSs.stream().mapToDouble(dotXSs -> dotXSs + dotRightSs).reduce(inkRightSs, Math::max);
    }
}
