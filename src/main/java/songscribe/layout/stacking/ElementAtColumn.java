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

package songscribe.layout.stacking;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;
import songscribe.layout.Footprint;
import songscribe.layout.LayoutResult;
import songscribe.layout.NoteGeometry;
import songscribe.layout.StaffExtents;
import songscribe.layout.VerticalBand;

/** A staff element at the absolute X of its column. */
record ElementAtColumn<E extends StaffElement>(E element, double columnXSs) {

    Footprint centeredOverNotehead(double widthSs) {
        return new Footprint(columnXSs + NoteGeometry.centeredOffsetSs(element, widthSs), widthSs);
    }

    /**
     * @param stemLayout {@code null} when the element has no stem
     * @return the span of the element's head, extended to the tip of its stem
     */
    VerticalBand drawnSpanSs(LayoutResult.@Nullable StemLayout stemLayout) {
        var headBounds = headBounds();

        if (stemLayout == null) {
            return headBounds;
        }

        return headBounds.union(new VerticalBand(stemLayout.tipYSs(), stemLayout.tipYSs()));
    }

    /**
     * Reserves the drawn span over the width of the element, on both sides of the staff.
     *
     * @param stemLayout {@code null} when the element has no stem
     */
    void reserveInto(StaffExtents extents, LayoutResult.@Nullable StemLayout stemLayout) {
        extents.reserveBothSides(noteheadFootprint(), drawnSpanSs(stemLayout));
    }

    private Footprint noteheadFootprint() {
        return new Footprint(columnXSs, element.getType().getElementWidthSs());
    }

    private VerticalBand headBounds() {
        var centerYSs = element.seatSp().toSs();
        var type = element.getType();

        return new VerticalBand(
            centerYSs + type.getNoteheadTopOffsetSs(), centerYSs + type.getNoteheadBottomOffsetSs());
    }
}
