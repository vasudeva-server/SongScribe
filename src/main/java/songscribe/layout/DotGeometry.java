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

import java.util.function.BiConsumer;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;

import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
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

    private static final double REST_DOT_GAP_SS = 0.5;

    private DotGeometry() {}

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
     * @param consumer takes the X and then the Y of each dot's origin, from the note's origin
     * @invariant the first dot is clear of the notehead, and of the flag of a note whose stem
     *     points up and that is {@link Beaming#UNBEAMED}
     * @invariant each dot is in the row that {@link #dotRowSp} gives
     */
    public static void forEachDotPosition(
        NoteElement note, Beaming beaming, BiConsumer<? super Double, ? super Double> consumer
    ) {
        var position = note.getStaffPosition();
        var yOffsetSs = rowOffsetSs(position, position);

        dotXsSs(firstDotXSs(note, beaming), note.dots())
            .forEach(dotXSs -> consumer.accept(dotXSs, yOffsetSs));
    }

    /**
     * @param consumer takes the X and then the Y of each dot's origin, from the rest's origin
     * @invariant each dot is centered in the space above the middle line, whatever the rest's seat
     */
    public static void forEachDotPosition(
        RestElement rest, BiConsumer<? super Double, ? super Double> consumer
    ) {
        var yOffsetSs = rowOffsetSs(StaffPosition.MIDDLE_LINE, rest.seatSp());

        dotXsSs(firstDotXSs(rest), rest.dots())
            .forEach(dotXSs -> consumer.accept(dotXSs, yOffsetSs));
    }

    /**
     * @param dotted the position whose {@link #dotRowSp} the dots are in
     * @param origin the position that the offset is measured from
     */
    private static double rowOffsetSs(StaffPosition dotted, StaffPosition origin) {
        return (dotRowSp(dotted) - origin.value()) * Staff.HALF_SPACE_SS;
    }

    /**
     * @return the X, from the note's origin, of the right edge of the head and its dots. A flag
     *     does not count, although it can push the dots to the right
     */
    public static double dotsRightExtentSs(NoteElement note, Beaming beaming) {
        return rightExtentSs(
            note.getType().getElementWidthSs(), dotXsSs(firstDotXSs(note, beaming), note.dots()));
    }

    /**
     * @return the X, from the rest's origin, of the right edge of the rest and its dots
     */
    public static double dotsRightExtentSs(RestElement rest) {
        return rightExtentSs(rest.getGlyphWidthSs(), dotXsSs(firstDotXSs(rest), rest.dots()));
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

    private static double firstDotXSs(RestElement rest) {
        return SMuFLMetadata.advanceWidthSs(rest.glyph()) + REST_DOT_GAP_SS;
    }

    private static DoubleStream dotXsSs(double firstXSs, Dots dots) {
        return IntStream.range(0, dots.count()).mapToDouble(i -> firstXSs + i * DOT_SPACING_SS);
    }

    private static double rightExtentSs(double baseRightSs, DoubleStream dotXsSs) {
        var dotRightSs = SMuFLMetadata.bboxSs(SMuFLGlyph.AUGMENTATION_DOT).rightSs();

        return dotXsSs.map(dotXSs -> dotXSs + dotRightSs).reduce(baseRightSs, Math::max);
    }
}
