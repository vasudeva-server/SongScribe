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

import songscribe.layout.TrillGeometry;

/**
 * A SMuFL line segment glyph tiled along one baseline. All coordinates are in staff spaces.
 *
 * @param tile        the glyph tiled along the run
 * @param line        where the run starts and how many glyphs it holds
 * @param baselineYSs the Y every glyph is drawn at
 */
record GlyphRun(ScaledGlyph tile, TrillGeometry.WavyLine line, double baselineYSs) {

    /**
     * Leaves the font and transform of {@code g2} as it found them.
     *
     * @param g2 the graphics context, with the staff-space transform applied
     */
    void draw(Graphics2D g2) {
        for (var i = 0; i < line.tileCount(); i++) {
            tile.draw(g2, new Point2D.Double(line.startXSs() + i * tile.advanceSs(), baselineYSs));
        }
    }
}
