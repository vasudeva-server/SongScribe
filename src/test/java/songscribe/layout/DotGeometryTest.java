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

import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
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
import songscribe.dom.RestElement;
import songscribe.dom.Stem;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.restOf;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/** The dots of a note or a rest, against the space reserved for them. */
class DotGeometryTest extends UnitTest {

    private static final double INK_TOLERANCE_SS = 0.001;

    private static final StaffPosition SPACE_ABOVE_MIDDLE_LINE = new StaffPosition(-1);

    private static Stream<ElementType> noteTypes() {
        return Arrays.stream(ElementType.values()).filter(ElementType::isNote);
    }

    @ParameterizedTest
    @MethodSource("noteTypes")
    void testNoteDotsStandApartInASpaceClearOfTheInkAndFillTheReservedSpace(ElementType type) {
        for (var position = StaffPosition.MIN.value(); position <= StaffPosition.MAX.value(); position++) {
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
    void testTheFirstDotOfARestStandsTheSameGapFromTheInkBesideIt(NoteValue value) {
        var rest = restOf(value, Dots.ONE);
        var row = DotGeometry.dotRow(rest);
        var inkRightSs = dotLeftSs(row.xsSs().getFirst()) - DotGeometry.REST_DOT_GAP_SS;

        assertThat(hasInkBesideTheDots(rest, row, inkRightSs - INK_TOLERANCE_SS)).isTrue();
        assertThat(hasInkBesideTheDots(rest, row, inkRightSs + INK_TOLERANCE_SS)).isFalse();
    }

    /** Whether the rest has ink to the right of {@code fromXSs} at the height of its dots. */
    private static boolean hasInkBesideTheDots(RestElement rest, DotRow row, double fromXSs) {
        var dotBox = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).translateYSs(row.yOffsetSs());
        var ink = new Area(BravuraFont.glyphOutline(rest.glyph()));
        ink.intersect(new Area(new Rectangle2D.Double(
            fromXSs, dotBox.topSs(), rest.getGlyphWidthSs(), dotBox.heightSs())));

        return !ink.isEmpty();
    }

    @ParameterizedTest
    @EnumSource(NoteValue.class)
    void testRestDotsStandApartAboveTheMiddleLineAndFillTheReservedSpace(NoteValue value) {
        for (var dots : Dots.values()) {
            var rest = restOf(value, dots);
            var row = DotGeometry.dotRow(rest);

            assertThat(row.xsSs()).as("%s", dots).hasSize(dots.count());
            assertThat(rest.seatSp().toSs() + row.yOffsetSs()).as("%s", dots)
                .isCloseTo(SPACE_ABOVE_MIDDLE_LINE.toSs(), within(TOLERANCE_SS));
            assertDotsStandApart(row, dots.toString());

            assertThat(DotGeometry.dotsRightExtentSs(rest)).as("%s", dots)
                .isCloseTo(rightExtentSs(rest.getGlyphWidthSs(), row.xsSs()), within(TOLERANCE_SS));
        }
    }

    private static void assertNoteDots(NoteElement note, Beaming beaming, String description) {
        var row = DotGeometry.dotRow(note, beaming);
        var headRightSs = note.headBBoxSs().rightSs();
        var flagBox = StemGeometry.flagBBoxLocalSs(note, beaming);
        var obstructionRightSs = note.direction().isUp() && flagBox != null
            ? Math.max(headRightSs, flagBox.rightSs())
            : headRightSs;
        var position = note.getStaffPosition();
        var rowSp = (position.toSs() + row.yOffsetSs()) / Staff.HALF_SPACE_SS;
        var nearestRowSp = (int) Math.round(rowSp);

        assertThat(row.xsSs()).as(description).hasSize(note.dots().count()).allSatisfy(dotXSs ->
            assertThat(dotLeftSs(dotXSs)).isGreaterThanOrEqualTo(obstructionRightSs));
        assertDotsStandApart(row, description);
        assertThat(rowSp).as(description).isCloseTo(nearestRowSp, within(TOLERANCE_SS));
        // Staff lines are at the even positions, so an odd one is a space.
        assertThat(Math.floorMod(nearestRowSp, 2)).as(description).isOne();
        assertThat(nearestRowSp).as(description).isIn(position.value(), position.value() - 1);

        assertThat(DotGeometry.dotsRightExtentSs(note, beaming)).as(description)
            .isCloseTo(rightExtentSs(headRightSs, row.xsSs()), within(TOLERANCE_SS));
    }

    private static void assertDotsStandApart(DotRow row, String description) {
        var xsSs = row.xsSs();
        var dotRightSs = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).rightSs();

        for (var i = 1; i < xsSs.size(); i++) {
            assertThat(dotLeftSs(xsSs.get(i))).as(description).isGreaterThan(xsSs.get(i - 1) + dotRightSs);
        }
    }

    private static double dotLeftSs(double dotXSs) {
        return dotXSs + SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).leftSs();
    }

    private static double rightExtentSs(double inkRightSs, List<Double> dotXsSs) {
        var dotRightSs = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).rightSs();

        return dotXsSs.stream().mapToDouble(dotXSs -> dotXSs + dotRightSs).reduce(inkRightSs, Math::max);
    }
}
