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

import java.awt.geom.Rectangle2D;

import songscribe.dom.Slide;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where the drawn {@link Slide} of a note stands, in layout space.
 */
public sealed interface SlideLayout {

    /** The drawn segment of a {@link Slide#GLISSANDO}. */
    record Glissando(
        double startXSs, double startYSs, double endXSs, double endYSs,
        double angle, double length
    ) implements SlideLayout {}

    /** The drawn glyph of a {@link Slide#FALL}, by its glyph origin. */
    record Fall(double originXSs, double originYSs) implements SlideLayout {

        public static final SMuFLGlyph GLYPH = SMuFLGlyph.BRASS_FALL_LIP_SHORT;

        public Rectangle2D.Double inkBoundsSs() {
            var bbox = SMuFLMetadata.bboxSs(GLYPH);

            return new Rectangle2D.Double(
                originXSs + bbox.leftSs(),
                originYSs + bbox.topSs(),
                bbox.widthSs(),
                bbox.heightSs()
            );
        }

        public Fall translateXSs(double deltaXSs) {
            return new Fall(originXSs + deltaXSs, originYSs);
        }
    }
}
