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

import songscribe.dom.DynamicAttachment;
import songscribe.dom.StaffElement;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where a {@link DynamicAttachment}'s glyph sits on its note. The structural stacker seats a
 * dynamic with it, and {@link HairpinEndpoints} stops a wedge clear of the same box.
 */
public final class DynamicGeometry {

    private DynamicGeometry() {}

    /**
     * The ink box of the dynamic's glyph, not its advance box: for the italic dynamic glyphs the
     * advance box is narrower than the ink.
     */
    public static BBox inkSs(DynamicAttachment dynamic) {
        return SMuFLMetadata.bboxSs(dynamic.getType().getGlyph());
    }

    public static double widthSs(DynamicAttachment dynamic) {
        return inkSs(dynamic).widthSs();
    }

    /** The left edge of the ink, as an offset from the column origin. */
    public static double inkLeftOffsetSs(StaffElement element, DynamicAttachment dynamic) {
        return NoteGeometry.centeredOffsetSs(element, widthSs(dynamic));
    }

    /** The left edge of the advance box, which is the glyph origin, as an offset from the column origin. */
    static double advanceLeftOffsetSs(StaffElement element, DynamicAttachment dynamic) {
        return inkLeftOffsetSs(element, dynamic) - inkSs(dynamic).leftSs();
    }

    /** The right edge of the advance box, as an offset from the column origin. */
    static double advanceRightOffsetSs(StaffElement element, DynamicAttachment dynamic) {
        return advanceLeftOffsetSs(element, dynamic)
            + SMuFLMetadata.advanceWidthSs(dynamic.getType().getGlyph());
    }

    public static Footprint footprint(ElementColumn column, DynamicAttachment dynamic) {
        return new Footprint(
            column.getXSs() + inkLeftOffsetSs(column.getElement(), dynamic),
            widthSs(dynamic));
    }
}
