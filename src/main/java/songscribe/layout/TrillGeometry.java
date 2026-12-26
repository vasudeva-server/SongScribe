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

import songscribe.dom.Trill;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Layout geometry for {@link Trill} markings. The layout of a trill over several notes runs from
 * the left edge of its sign to the right edge of the last note head.
 */
public final class TrillGeometry {

    private static final double GLYPH_WIDTH_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.ORNAMENT_TRILL).widthSs();

    // A span is built from two edges, so a span exactly n glyphs wide can measure a rounding
    // error short of n advances.
    private static final double WHOLE_GLYPH_TOLERANCE = 1e-9;

    private TrillGeometry() {}

    /** The wavy line that follows the sign of a trill over several notes. */
    public static final class WavyLine {

        private final double startXSs;
        private final int tileCount;

        private WavyLine(double startXSs, int tileCount) {
            this.startXSs = startXSs;
            this.tileCount = tileCount;
        }

        /** @return where the first tile's pen origin sits */
        public double startXSs() {
            return startXSs;
        }

        /** @return how many tiles the line holds, at least one */
        public int tileCount() {
            return tileCount;
        }
    }

    /**
     * The sign's ink starts at the extent's left edge, and the line starts one advance width of the
     * sign right of the sign's origin. It holds as many whole tiles as fit from there to the right
     * edge of the extent, and one when none fits, so its ink can end before or after that edge. It
     * is never stretched or squeezed to fit. A length that measures a rounding error short of a
     * whole number of tiles holds that whole number.
     *
     * @param extent the footprint of the layout of a trill over several notes
     * @invariant the line holds at least one tile
     */
    public static WavyLine wavyLine(Footprint extent) {
        var startXSs = extent.xSs()
            - SMuFLMetadata.bboxSs(SMuFLGlyph.ORNAMENT_TRILL).leftSs()
            + SMuFLMetadata.advanceWidthSs(SMuFLGlyph.ORNAMENT_TRILL);
        var tileAdvanceSs = SMuFLMetadata.advanceWidthSs(SMuFLGlyph.WIGGLE_TRILL_FASTER);
        var tileCount = (int) Math.floor((extent.rightXSs() - startXSs) / tileAdvanceSs + WHOLE_GLYPH_TOLERANCE);

        return new WavyLine(startXSs, Math.max(1, tileCount));
    }

    public static double glyphLeftXSs(ElementColumn column) {
        return column.getXSs() + NoteGeometry.centeredOffsetSs(column.getElement(), GLYPH_WIDTH_SS);
    }

    public static Footprint footprint(Trill trill, LineColumns.SpanColumns columns) {
        var leftXSs = glyphLeftXSs(columns.anchorColumn());

        if (trill.isSingleNote()) {
            return new Footprint(leftXSs, GLYPH_WIDTH_SS);
        }

        return Footprint.spanning(leftXSs, columns.endColumn().getNoteheadRightEdgeXSs());
    }
}
