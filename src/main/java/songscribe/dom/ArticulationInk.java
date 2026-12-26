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

package songscribe.dom;

import java.awt.Shape;

import songscribe.smufl.BBox;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * What an articulation draws. Sealed so that a renderer switching on it draws every kind.
 */
public sealed interface ArticulationInk {

    /** @return the width of the ink, which is the same on both sides of the note */
    double widthSs();

    /** @return the height of the ink, which is the same on both sides of the note */
    double heightSs();

    /** @return the box of the ink that is drawn on {@code side}, around the ink's own origin */
    BBox boundsSs(Direction side);

    /** @return the outline of the ink that is drawn on {@code side}, around the ink's own origin */
    Shape outlineSs(Direction side);

    /** The two glyphs must have boxes of one width and one height. */
    record Glyphs(SMuFLGlyph above, SMuFLGlyph below) implements ArticulationInk {

        public Glyphs {
            var aboveBox = SMuFLMetadata.bboxSs(above);
            var belowBox = SMuFLMetadata.bboxSs(below);

            if (aboveBox.widthSs() != belowBox.widthSs() || aboveBox.heightSs() != belowBox.heightSs()) {
                throw new IllegalArgumentException(
                    above + " and " + below + " differ in size: " + aboveBox + ", " + belowBox);
            }
        }

        public SMuFLGlyph on(Direction side) {
            return side.isUp() ? above : below;
        }

        @Override
        public double widthSs() {
            return SMuFLMetadata.bboxSs(above).widthSs();
        }

        @Override
        public double heightSs() {
            return SMuFLMetadata.bboxSs(above).heightSs();
        }

        @Override
        public BBox boundsSs(Direction side) {
            return SMuFLMetadata.bboxSs(on(side));
        }

        @Override
        public Shape outlineSs(Direction side) {
            return BravuraFont.glyphOutline(on(side));
        }
    }

    /** In staff spaces with Y down. */
    record Outline(Shape shape) implements ArticulationInk {

        @Override
        public double widthSs() {
            return shape.getBounds2D().getWidth();
        }

        @Override
        public double heightSs() {
            return shape.getBounds2D().getHeight();
        }

        @Override
        public BBox boundsSs(Direction side) {
            return BBox.of(shape.getBounds2D());
        }

        @Override
        public Shape outlineSs(Direction side) {
            return shape;
        }
    }
}
