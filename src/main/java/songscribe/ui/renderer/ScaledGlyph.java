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

package songscribe.ui.renderer;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.GraphicsState;

/**
 * A SMuFL glyph drawn at a uniform scale of its design size, in both X and Y.
 */
record ScaledGlyph(SMuFLGlyph glyph, double scale) {

    private static final double DESIGN_SCALE = 1d;

    static ScaledGlyph atDesignSize(SMuFLGlyph glyph) {
        return new ScaledGlyph(glyph, DESIGN_SCALE);
    }

    double advanceSs() {
        return SMuFLMetadata.advanceWidthSs(glyph) * scale;
    }

    /**
     * Negative when the ink rises above the baseline.
     */
    double inkTopYSs() {
        return SMuFLMetadata.bboxSs(glyph).topSs() * scale;
    }

    /**
     * The origin X that puts the left edge of the ink at {@code leftXSs}. Layout positions are that
     * edge, but SMuFL glyphs are drawn from their origin, and the ink of a glyph can start to the
     * left or to the right of it.
     */
    double originXSs(double leftXSs) {
        return leftXSs - SMuFLMetadata.bboxSs(glyph).leftSs() * scale;
    }

    /**
     * The origin Y that puts the top edge of the ink at {@code topYSs}. Layout positions are that
     * edge, but SMuFL glyphs are drawn from their origin; {@code topY + height} would place a glyph
     * that extends below its origin too low.
     */
    double originYSs(double topYSs) {
        return topYSs - inkTopYSs();
    }

    /**
     * Draws in the color that is set on {@code g2}.
     */
    void draw(Graphics2D g2, Point2D originSs) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setFont(BravuraFont.fontAt(scale));
            g2.drawString(glyph.asString(), (float) originSs.getX(), (float) originSs.getY());
        }
    }
}
