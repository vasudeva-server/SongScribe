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

import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Where the preview of an element, or an insertion marker for it, is drawn against a finished
 * {@link LayoutResult}. Use it only while the line holds the elements that the result lays out. A
 * measurement of the element is held, so a change of the element in place needs a new instance.
 */
public final class PreviewPlacement {

    private static final double PREVIEW_BEFORE_FIRST_OFFSET_SS = 1.875;  // 15px

    private final LayoutResult layoutResult;
    private final StaffElement element;
    private final Line line;

    /** Null until the X of an element after the last one, or on an empty line, is first asked. */
    private @Nullable InsertionPlacement appended = null;

    public PreviewPlacement(LayoutResult layoutResult, StaffElement element) {
        this.layoutResult = layoutResult;
        this.element = element;
        line = layoutResult.lineColumns().line();
    }

    /**
     * A preview {@linkplain PreviewSlot.OnElement on an element}, the final barline included, is
     * centered on the element, except on a bar that is
     * {@linkplain LayoutResult#isPinnedAtStaffEnd pinned}. There the preview of another bar keeps the
     * right edge of the pinned bar, which is where the committed layout puts the replacement. On the
     * bar that ends the song every preview keeps that edge. On a line that holds only the bar that
     * ends the song, the preview is beside it.
     * <p>
     * A preview {@linkplain PreviewSlot.Beside beside the elements} stands in one of these places:
     * <ul>
     * <li>on a line with no element in front of the bar that closes it, where the committed layout puts
     *     the element, whatever the index;</li>
     * <li>before the first element, left of it;</li>
     * <li>between two elements, centered in the room from the right side of the first one's glyph to
     *     the origin of the second one;</li>
     * <li>after the last element of a line that has room to spare, where the committed layout puts
     *     the element, for as long as the elements in front of it stay where they are;</li>
     * <li>after the last element of a line where the element does not fit, centered in the room
     *     between the last element and the barline that closes the line, or the end of the staff when
     *     no barline closes it.</li>
     * </ul>
     * The barline that closes a line is the bar that ends the song, a bar in front of a cautionary key
     * signature, or the barline that a cautionary draws. An insertion index past the bar that closes
     * the line counts as after the last element in front of that bar. A bar takes the place of the
     * barline that a cautionary draws, so the room for a bar goes on to the end of the staff.
     *
     * @return the X of the preview element's origin
     */
    public double previewXSs(PreviewSlot slot) {
        if (slot instanceof PreviewSlot.OnElement onElement && line.effectiveElementCount() > 0) {
            return onElementXSs(onElement.elementIndex());
        }

        return besideElementsXSs(slot.index());
    }

    /**
     * The marker stands where {@link #previewXSs} puts a preview that is
     * {@linkplain PreviewSlot.Beside beside the elements} at the same index.
     *
     * @return the X of the element's origin, not of its center
     */
    public double insertionMarkerXSs(int insertionIndex) {
        return besideElementsXSs(insertionIndex);
    }

    private double onElementXSs(int elementIndex) {
        var hovered = line.getElement(elementIndex);
        var column = layoutResult.requireElementColumn(hovered);

        // The layout fixes the right edge of a pinned bar, so a wider or narrower replacement keeps
        // that edge (e.g. REPEAT_RIGHT replacing FINAL_DOUBLE_BARLINE).
        if (layoutResult.isPinnedAtStaffEnd(hovered)
            && (line.isTerminalAt(elementIndex) || element.getType().isBar())) {

            var measuredPreview = new ElementColumn.MeasuredElement(element, element.getGlyphWidthSs());

            return column.getRightEdgeXSs()
                - ElementColumn.Extents.of(measuredPreview, Beaming.UNBEAMED).right().fullSs();
        }

        // Center the preview's glyph on the hovered element's glyph rather than aligning the two
        // origins: a preview narrower than what it would replace — a thin barline over a notehead —
        // otherwise sits against that element's left edge instead of on it. Both widths are measured
        // the same way, so a preview of the hovered element's own type still lands exactly on it.
        return column.getXSs() + (hovered.getGlyphWidthSs() - element.getGlyphWidthSs()) / 2;
    }

    private double besideElementsXSs(int insertionIndex) {
        // The bar that closes the line is no neighbor for spacing the preview, however far it stands
        // from the music.
        var lastInsertionIndex = layoutResult.lastInsertionIndex();

        if (lastInsertionIndex == 0) {
            return appendedPlacement().xSs();
        }

        if (insertionIndex == 0) {
            var firstColumn = layoutResult.requireElementColumn(line.getElement(0));
            return firstColumn.getXSs() - PREVIEW_BEFORE_FIRST_OFFSET_SS;
        }

        if (insertionIndex >= lastInsertionIndex) {
            var lastColumn = layoutResult.requireElementColumn(line.getElement(lastInsertionIndex - 1));
            var placement = appendedPlacement();
            var naturalXSs = placement.xSs();

            // The line can already be visually full — its committed elements compressed to fit —
            // so the preview's default spacing can overrun what room is actually left. Splitting the
            // remaining room between the last real element and the boundary reads as the preview
            // floating past the end of the line, rather than pinned flush against the boundary.
            var boundarySs = endOfInsertionRoomXSs();

            if (naturalXSs + placement.column().getRightExtentSs() > boundarySs) {
                return centeredBehindSs(lastColumn, boundarySs);
            }

            return naturalXSs;
        }

        var prevColumn = layoutResult.requireElementColumn(line.getElement(insertionIndex - 1));
        var currColumn = layoutResult.requireElementColumn(line.getElement(insertionIndex));

        // The next element's origin is its drawn left edge.
        return centeredBehindSs(prevColumn, currColumn.getXSs());
    }

    /** The placement of the element at the last insertion index, the only index that is measured. */
    private InsertionPlacement appendedPlacement() {
        var placement = appended;

        if (placement == null) {
            placement = InsertionPlacement.of(layoutResult, layoutResult.lastInsertionIndex(), element);
            appended = placement;
        }

        return placement;
    }

    /** @return the X of the barline that closes the line, or of the staff's right margin */
    private double endOfInsertionRoomXSs() {
        var lastInsertionIndex = layoutResult.lastInsertionIndex();

        if (line.elementCount() > lastInsertionIndex) {
            return layoutResult.requireElementColumn(line.getElement(lastInsertionIndex)).getXSs();
        }

        // A bar takes the place of the barline that the cautionary draws, so it is not kept off it.
        return layoutResult.cautionaryPlacement() instanceof CautionaryKeySignature.Placement.WithBarLine withBarLine
            && !element.getType().isBar()
            ? withBarLine.barLineXSs()
            : line.getSong().getLineWidthSs().value();
    }

    /**
     * A preview wider than the room straddles it equally. The width centered is the element's own
     * drawn width, not its column's spacing footprint.
     */
    private double centeredBehindSs(ElementColumn previousColumn, double roomEndSs) {
        // The room starts at the previous element's drawn right edge. Extents are deliberately not
        // consulted: a flag, dot or accidental does not shrink the room, but the glyphs themselves
        // do — starting the room at the previous element's own origin would center the preview over
        // that element's notehead rather than in the space beside it. The width is the element's, not
        // its type's: a mid-line key change's type width is only a one-accidental floor, so the
        // room would otherwise start inside the signature and the marker land on its accidentals.
        var roomStartSs = previousColumn.getXSs() + previousColumn.getElement().getGlyphWidthSs();

        return roomStartSs + (roomEndSs - roomStartSs - element.getGlyphWidthSs()) / 2;
    }
}
