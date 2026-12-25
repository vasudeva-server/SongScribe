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

import songscribe.layout.DotRow;
import songscribe.smufl.SMuFLGlyph;

/** Draws a row of augmentation dots. */
final class DotRowRenderer {

    private DotRowRenderer() {
    }

    /**
     * Draws in the color that is set on {@code g2}.
     *
     * @param g2 the graphics, translated to the origin of the note or the rest
     */
    static void draw(Graphics2D g2, DotRow row) {
        var dot = ScaledGlyph.atDesignSize(SMuFLGlyph.AUGMENTATION_DOT);

        for (var dotXSs : row.xsSs()) {
            dot.draw(g2, new Point2D.Double(dotXSs, row.yOffsetSs()));
        }
    }
}
