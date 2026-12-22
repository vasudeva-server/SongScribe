/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.layout;

import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where the augmentation dots of a note or a rest are drawn, so that reserved space matches the
 * ink. Coordinates are in staff spaces, with Y growing downward.
 */
public final class DotGeometry {

    // LilyPond stacks dots with a gap of one dot width between them.
    private static final double DOT_SPACING_SS =
        SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT) * 2;

    static final double REST_DOT_GAP_SS = 0.5;

    private static final Map<InkRow, Double> INK_RIGHTS_SS = new ConcurrentHashMap<>();

    private DotGeometry() {}

    private record InkRow(SMuFLGlyph glyph, double yOffsetSs) {}

    /**
     * A dot never sits on a staff line: the dots of a note on a line are in the space above it.
     *
     * @return the row of the dots of a note at {@code position}, counted like a
     *     {@link StaffPosition}; it can lie outside the range of one
     */
    public static int dotRowSp(StaffPosition position) {
        return position.isOnLine() ? position.value() - 1 : position.value();
    }

    /**
     * @invariant the first dot is clear of the notehead, and of the flag of a note whose stem
     *     points up and that is {@link Beaming#UNBEAMED}
     * @invariant each dot is in the row that {@link #dotRowSp} gives
     * @invariant each dot is to the right of the one before it and does not touch it
     */
    public static DotRow dotRow(NoteElement note, Beaming beaming) {
        var position = note.getStaffPosition();

        return new DotRow(
            rowOffsetSs(position) - position.toSs(),
            dotXsSs(firstDotXSs(note, beaming), note.dots()));
    }

    /**
     * @invariant each dot is centered in the space above the middle line, whatever the rest's seat
     * @invariant the first dot is {@value #REST_DOT_GAP_SS} staff spaces to the right of the rest's
     *     ink at the height of the dot. Ink above or below the dot can reach further right
     * @invariant each dot is to the right of the one before it and does not touch it
     */
    public static DotRow dotRow(RestElement rest) {
        var yOffsetSs = rowOffsetSs(StaffPosition.MIDDLE_LINE) - rest.seatSp().toSs();
        var inkRightSs = INK_RIGHTS_SS.computeIfAbsent(
            new InkRow(rest.glyph(), yOffsetSs), DotGeometry::inkRightSs);

        return new DotRow(yOffsetSs, dotXsSs(inkRightSs + REST_DOT_GAP_SS, rest.dots()));
    }

    private static double inkRightSs(InkRow row) {
        var dotBox = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).translateYSs(row.yOffsetSs());
        var glyphBox = SMuFLMetadata.bboxSs(row.glyph());
        var ink = new Area(BravuraFont.glyphOutline(row.glyph()));
        ink.intersect(new Area(new Rectangle2D.Double(
            glyphBox.leftSs(), dotBox.topSs(), glyphBox.widthSs(), dotBox.heightSs())));

        return ink.getBounds2D().getMaxX();
    }

    /**
     * @param dotted the position whose {@link #dotRowSp} the dots are in
     * @return the Y of the row, from the middle line
     */
    private static double rowOffsetSs(StaffPosition dotted) {
        return dotRowSp(dotted) * Staff.HALF_SPACE_SS;
    }

    /**
     * @return the X, from the note's origin, of the right edge of the head and its dots. A flag
     *     does not count, although it can push the dots to the right
     */
    public static double dotsRightExtentSs(NoteElement note, Beaming beaming) {
        return rightExtentSs(note.getType().getElementWidthSs(), dotRow(note, beaming));
    }

    /**
     * @return the X, from the rest's origin, of the right edge of the rest and its dots
     */
    public static double dotsRightExtentSs(RestElement rest) {
        return rightExtentSs(rest.getGlyphWidthSs(), dotRow(rest));
    }

    private static double firstDotXSs(NoteElement note, Beaming beaming) {
        var obstructionRightSs = note.headBBoxSs().rightSs();

        if (note.direction().isUp()) {
            var flagBBox = StemGeometry.flagBBoxLocalSs(note, beaming);

            if (flagBBox != null) {
                obstructionRightSs = Math.max(obstructionRightSs, flagBBox.rightSs());
            }
        }

        return obstructionRightSs + SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT);
    }

    private static List<Double> dotXsSs(double firstXSs, Dots dots) {
        return IntStream.range(0, dots.count())
            .mapToObj(i -> firstXSs + i * DOT_SPACING_SS)
            .toList();
    }

    private static double rightExtentSs(double baseRightSs, DotRow row) {
        var dotRightSs = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).rightSs();

        return row.xsSs().stream()
            .mapToDouble(dotXSs -> dotXSs + dotRightSs)
            .reduce(baseRightSs, Math::max);
    }
}
