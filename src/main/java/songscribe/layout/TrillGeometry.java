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

import java.util.List;
import java.util.stream.IntStream;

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

    // A span is built from two edges, so a span exactly n tiles wide can measure a rounding
    // error short of n advances.
    private static final double WHOLE_TILE_TOLERANCE = 1e-9;

    private TrillGeometry() {}

    /**
     * The wavy line that follows the sign of a trill over several notes. Each tile starts one
     * advance width of the glyph right of the one before it, and the line is never stretched or
     * squeezed to fit.
     */
    public static final class WavyLine {

        private static final SMuFLGlyph TILE_GLYPH = SMuFLGlyph.WIGGLE_TRILL_FASTER;

        private static final double TILE_ADVANCE_SS = SMuFLMetadata.advanceWidthSs(TILE_GLYPH);

        private final List<Double> tileOriginXsSs;

        private WavyLine(double startXSs, int tileCount) {
            tileOriginXsSs = IntStream.range(0, tileCount)
                .mapToObj(i -> startXSs + i * TILE_ADVANCE_SS)
                .toList();
        }

        /** @return the glyph that the line repeats, which is drawn at its design size */
        public SMuFLGlyph tileGlyph() {
            return TILE_GLYPH;
        }

        /** @return the X of the glyph origin of each tile, from left to right; at least one */
        public List<Double> tileOriginXsSs() {
            return tileOriginXsSs;
        }
    }

    /**
     * @param extent the footprint of the layout of a trill
     * @return the X of the glyph origin of the sign, which puts the left edge of its ink at the left
     *         edge of the extent
     */
    public static double signOriginXSs(Footprint extent) {
        return extent.xSs() - SMuFLMetadata.bboxSs(SMuFLGlyph.ORNAMENT_TRILL).leftSs();
    }

    /**
     * The line starts one advance width of the sign right of the sign's origin, which
     * {@link #signOriginXSs} answers. It holds as many whole tiles as fit from there to the right
     * edge of the extent, and one when none fits, so its ink can end before or after that edge. A
     * length that measures a rounding error short of a whole number of tiles holds that whole
     * number.
     *
     * @param extent the footprint of the layout of a trill over several notes
     * @invariant the line holds at least one tile
     */
    public static WavyLine wavyLine(Footprint extent) {
        var startXSs = signOriginXSs(extent) + SMuFLMetadata.advanceWidthSs(SMuFLGlyph.ORNAMENT_TRILL);
        var lengthInTiles = (extent.rightXSs() - startXSs) / WavyLine.TILE_ADVANCE_SS;
        var tileCount = (int) Math.floor(lengthInTiles + WHOLE_TILE_TOLERANCE);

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
