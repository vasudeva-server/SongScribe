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
import java.util.function.DoubleConsumer;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;

import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/** Where the augmentation dots of a note or a rest are drawn, so that reserved space matches the ink. */
public final class DotGeometry {

    // Center-to-center spacing between consecutive augmentation dots (in ss): one dot glyph
    // plus a one-dot-width gap, following LilyPond's stack-by-one-dot-width convention.
    private static final double DOT_SPACING_SS =
        SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT) * 2;

    private static final double REST_DOT_GAP_SS = 0.5;

    private DotGeometry() {}

    /**
     * @return the row, in half staff spaces from the middle line, of the dots of a note at
     *     {@code position}: a dot never sits on a staff line
     */
    public static int dotRowSp(StaffPosition position) {
        return position.isOnLine() ? position.value() - 1 : position.value();
    }

    /**
     * @param consumer takes each dot's note-local X, and its Y relative to the note
     */
    public static void forEachDotPosition(
        NoteElement note, Beaming beaming, BiConsumer<? super Double, ? super Double> consumer
    ) {
        var position = note.getStaffPosition();
        var yOffsetSs = (dotRowSp(position) - position.value()) * Staff.HALF_SPACE_SS;

        dotXsSs(firstDotXSs(note, beaming), note.dots())
            .forEach(dotXSs -> consumer.accept(dotXSs, yOffsetSs));
    }

    /**
     * @param consumer takes each dot's X, relative to the rest
     */
    public static void forEachDotPosition(RestElement rest, DoubleConsumer consumer) {
        dotXsSs(firstDotXSs(rest), rest.dots()).forEach(consumer);
    }

    /**
     * @return the note-local right edge of the head and its dots
     */
    public static double dotsRightExtentSs(NoteElement note, Beaming beaming) {
        return rightExtentSs(
            note.getType().getElementWidthSs(), dotXsSs(firstDotXSs(note, beaming), note.dots()));
    }

    /**
     * @return the right edge of the rest and its dots, relative to the rest
     */
    public static double dotsRightExtentSs(RestElement rest) {
        return rightExtentSs(rest.getGlyphWidthSs(), dotXsSs(firstDotXSs(rest), rest.dots()));
    }

    /**
     * The dot sits one augmentation-dot width right of the note's right-most obstruction: the
     * notehead, unless an unbeamed up-stem flag extends further right.
     */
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
