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

import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.StaffElement;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where the glyph of the text dynamic on one element sits on that element.
 */
public final class DynamicGeometry {

    private final StaffElement element;
    private final DynamicAttachment dynamic;

    private DynamicGeometry(StaffElement element, DynamicAttachment dynamic) {
        this.element = element;
        this.dynamic = dynamic;
    }

    /**
     * @return null when {@code element} has no text dynamic
     */
    public static @Nullable DynamicGeometry on(StaffElement element) {
        var dynamic = element.findAttachment(AttachmentKind.DYNAMIC);

        return dynamic == null ? null : new DynamicGeometry(element, dynamic);
    }

    StaffElement element() {
        return element;
    }

    public DynamicAttachment dynamic() {
        return dynamic;
    }

    private SMuFLGlyph glyph() {
        return dynamic.getType().getGlyph();
    }

    /**
     * The ink box of the dynamic's glyph, not its advance box: for the italic dynamic glyphs the
     * advance box is narrower than the ink.
     */
    public BBox inkSs() {
        return SMuFLMetadata.bboxSs(glyph());
    }

    /** The left edge of the ink, as an offset from the column origin. */
    private double inkLeftOffsetSs() {
        return NoteGeometry.centeredOffsetSs(element, inkSs().widthSs());
    }

    /** The left edge of the advance box, which is the glyph origin, as an offset from the column origin. */
    double advanceLeftOffsetSs() {
        return inkLeftOffsetSs() - inkSs().leftSs();
    }

    /** The right edge of the advance box, as an offset from the column origin. */
    double advanceRightOffsetSs() {
        return advanceLeftOffsetSs() + SMuFLMetadata.advanceWidthSs(glyph());
    }

    /**
     * @param lineColumns the columns of the line that holds the element
     * @return the horizontal extent of the ink
     */
    public Footprint footprint(LineColumns lineColumns) {
        return new Footprint(
            lineColumns.require(element).getXSs() + inkLeftOffsetSs(), inkSs().widthSs());
    }
}
