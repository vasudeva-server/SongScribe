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

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.StaffElement;

/**
 * The clickable rectangle of a note head, in the layout space of
 * {@link songscribe.hit.HitRegistry}.
 */
public final class ElementHitGeometry {

    /**
     * A pixel constant is safe in layout geometry only because {@link DocumentScale} does not
     * vary with on-screen zoom.
     */
    private static final DocPx MIN_HIT_SIZE = new DocPx(8);

    private ElementHitGeometry() {
    }

    /**
     * @param element an element of the line that {@code layoutResult} lays out
     * @return a new rectangle
     */
    public static Rectangle2D.Double elementHitRectSs(LayoutResult layoutResult, StaffElement element) {
        var elementXSs = layoutResult.getElementXSs(element);
        var elementType = element.getType();

        // From the element, not from its type: a mid-line key change's type width is only a
        // floor, and a hit rect built from it would leave every accidental past the first
        // unclickable.
        var naturalWidthSs = element.getGlyphWidthSs();
        var naturalHeightSs = elementType.getFullElementHeightSs();

        // Layout space puts the staff midline at Y = 0, so the element's Y is the seat of its ink
        // alone.
        var elementYSs = element.seatSp().toSs();
        var topOffsetSs = elementType.getNoteheadTopOffsetSs();
        var minHitSizeSs = DocumentScale.toSs(MIN_HIT_SIZE).value();

        var xExpansionSs = Math.max(0, (minHitSizeSs - naturalWidthSs) / 2);
        var yExpansionSs = Math.max(0, (minHitSizeSs - naturalHeightSs) / 2);

        return new Rectangle2D.Double(
            elementXSs - xExpansionSs,
            elementYSs + topOffsetSs - yExpansionSs,
            naturalWidthSs + 2 * xExpansionSs,
            naturalHeightSs + 2 * yExpansionSs
        );
    }
}
