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
 * the left edge of its sign to the right edge of the last note head. The wavy line fills it with
 * whole tiles, at least one, so its ink can end before or after that edge.
 */
public final class TrillGeometry {

    private static final double GLYPH_WIDTH_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.ORNAMENT_TRILL).widthSs();

    private TrillGeometry() {}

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
