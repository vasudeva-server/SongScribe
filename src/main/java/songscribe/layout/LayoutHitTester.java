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

import org.jspecify.annotations.Nullable;

import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.StaffElement;

/**
 * Answers "what is under the mouse?" and where an inserted preview element is drawn, against a
 * finished {@link LayoutResult}. Call the delegating methods on the result rather than
 * constructing this directly.
 * <p>
 * Two promises hold for the X of a preview or an insertion marker while the mouse is over no
 * element. After the last element of a line that has room to spare, the X is where the committed
 * layout puts the element, for as long as the elements in front of it stay where they are. When the
 * element does not fit after the last element, it is centered in the room between the last element
 * and the barline that closes the line, or the end of the staff when no barline closes it. That
 * barline is the bar that ends the song, a bar in front of a cautionary key signature, or the barline
 * that a cautionary draws. A bar takes the place of the barline that a cautionary draws, so the room
 * for a bar goes on to the end of the staff.
 */
public final class LayoutHitTester {

    private static final double PREVIEW_BEFORE_FIRST_OFFSET_SS = 1.875;  // 15px

    private final LayoutResult layoutResult;

    LayoutHitTester(LayoutResult layoutResult) {
        this.layoutResult = layoutResult;
    }

    /**
     * Every line's header is a target, whether or not the line holds a key of its own.
     *
     * @return {@code null} when {@code mouseXSs} falls outside the header
     */
    public @Nullable Line hitTestHeaderKeyEdit(double mouseXSs, Line line) {
        return layoutResult.staffHeader().containsXSs(mouseXSs) ? line : null;
    }

    /**
     * The target is the run of accidentals and not the barline ahead of it, so clicking the
     * line's own barline still selects that element.
     *
     * @return the line after the one that this result lays out; {@code null} when no cautionary
     *         is drawn or {@code mouseXSs} falls outside its accidentals
     */
    public @Nullable Line hitTestCautionaryKeyEdit(double mouseXSs) {
        var cautionaryPlacement = layoutResult.cautionaryPlacement();

        if (cautionaryPlacement == null || !cautionaryPlacement.accidentalsContainXSs(mouseXSs)) {
            return null;
        }

        var line = layoutResult.lineColumns().line();
        return line.getSong().getLine(line.index() + 1);
    }

    /**
     * {@code line} must be the line that this result lays out, as it is now.
     *
     * @return {@code null} when {@code mouseXSs} does not fall within a mid-line key signature's
     *         column
     */
    public @Nullable KeyChangeElement hitTestMidLineKeyEdit(double mouseXSs, Line line) {
        var index = findElementAtXSs(mouseXSs, line);

        if (index == null) {
            return null;
        }

        var element = line.getElement(index);
        return element instanceof KeyChangeElement keyChange ? keyChange : null;
    }

    /**
     * Only X is checked. The hit zone is the glyph body, {@link ElementColumn#getXSs()} to
     * {@link ElementColumn#getRightEdgeXSs()}, so a leading accidental is not part of its element.
     * <p>
     * On an overlap the lower index wins: a grace note's column can overlap its host's, and the
     * grace note precedes its host.
     * <p>
     * {@code line} must be the line that this result lays out, as it is now.
     *
     * @return {@code null} if mouseXSs is not within any element column's bounds
     */
    public @Nullable Integer findElementAtXSs(double mouseXSs, Line line) {
        for (var i = 0; i < line.elementCount(); i++) {
            var column = layoutResult.requireElementColumn(line.getElement(i));

            if (mouseXSs < column.getXSs()) {
                break;
            }

            if (mouseXSs <= column.getRightEdgeXSs()) {
                return i;
            }
        }

        return null;
    }

    /**
     * The index is never past the bar that closes the line: the terminal, or a bar in front of a
     * cautionary. Everything right of the music in front of that bar answers the bar's
     * own index.
     * <p>
     * {@code line} must be the line that this result lays out, as it is now.
     */
    public int findInsertionIndex(double mouseXSs, Line line) {
        var lastInsertionIndex = lastInsertionIndex(line);

        if (lastInsertionIndex == 0) {
            return 0;
        }

        var elementAtX = findElementAtXSs(mouseXSs, line);

        if (elementAtX != null && elementAtX < lastInsertionIndex) {
            return elementAtX;
        }

        var firstColumn = layoutResult.requireElementColumn(line.getElement(0));

        if (mouseXSs < firstColumn.getXSs()) {
            return 0;
        }

        var lastColumn = layoutResult.requireElementColumn(line.getElement(lastInsertionIndex - 1));

        if (mouseXSs > lastColumn.getRightEdgeXSs()) {
            return lastInsertionIndex;
        }

        for (var i = 0; i < lastInsertionIndex - 1; i++) {
            var currentColumn = layoutResult.requireElementColumn(line.getElement(i));
            var nextColumn = layoutResult.requireElementColumn(line.getElement(i + 1));

            var currentRight = currentColumn.getRightEdgeXSs();
            var nextLeft = nextColumn.getXSs();

            if (mouseXSs > currentRight && mouseXSs < nextLeft) {
                return i + 1;
            }
        }

        return lastInsertionIndex;
    }

    /**
     * {@code line} must be the line that this result lays out, as it is now.
     * <p>
     * While the mouse is over an element, the final barline included, the preview is placed on that
     * element, whatever {@code insertionIndex} is. It is centered on the element, except on a bar that
     * is {@linkplain LayoutResult#isPinnedAtStaffEnd pinned}. There the preview of another bar keeps
     * the right edge of the pinned bar, which is where the committed layout puts the replacement. On
     * the bar that ends the song every preview keeps that edge.
     *
     * @return the X of the preview element's origin
     */
    public double previewXSs(int insertionIndex, double mouseXSs, StaffElement previewElement, Line line) {
        if (line.effectiveElementCount() > 0) {
            var onHoveredElementXSs = onHoveredElementXSs(mouseXSs, previewElement, line);

            if (onHoveredElementXSs != null) {
                return onHoveredElementXSs;
            }
        }

        return besideElementsXSs(insertionIndex, previewElement, line);
    }

    /**
     * {@code line} must be the line that this result lays out, as it is now.
     *
     * @param element the element whose place the marker shows
     * @return the X of the element's origin, not of its center
     */
    public double insertionMarkerXSs(int insertionIndex, StaffElement element, Line line) {
        return besideElementsXSs(insertionIndex, element, line);
    }

    /** @return {@code null} when the mouse is over no element */
    private @Nullable Double onHoveredElementXSs(double mouseXSs, StaffElement previewElement, Line line) {
        // The loop includes the terminal so hovering over it snaps the preview to its position.
        for (var i = 0; i < line.elementCount(); i++) {
            var element = line.getElement(i);
            var column = layoutResult.requireElementColumn(element);
            var elementXSs = column.getXSs();
            var rightEdgeXSs = elementXSs + column.getRightExtentSs();

            if (mouseXSs >= elementXSs && mouseXSs <= rightEdgeXSs) {
                // The layout fixes the right edge of a pinned bar, so a wider or narrower
                // replacement keeps that edge (e.g. REPEAT_RIGHT replacing FINAL_DOUBLE_BARLINE).
                if (layoutResult.isPinnedAtStaffEnd(element)
                    && (line.isTerminalAt(i) || previewElement.getType().isBar())) {

                    return rightEdgeXSs
                        - ElementColumn.Extents.of(previewElement, Beaming.UNBEAMED).right().fullSs();
                }

                // Center the preview's glyph on the hovered element's glyph rather than
                // aligning the two origins: a preview narrower than what it would replace —
                // a thin barline over a notehead — otherwise sits against that element's
                // left edge instead of on it. Both widths are measured the same
                // way, so a preview of the hovered element's own type still lands exactly
                // on it.
                return centeredInRoomSs(
                    elementXSs, elementXSs + element.getGlyphWidthSs(), previewElement);
            }
        }

        return null;
    }

    private boolean isBarBeforeCautionaryAt(int index, Line line) {
        return index == line.elementCount() - 1
            && layoutResult.cautionaryPlacement() instanceof CautionaryKeySignature.Placement.AccidentalsOnly;
    }

    /**
     * Nothing is inserted behind the bar that closes the line, on a line that overflows the staff
     * either, so this does not ask whether the layout pins the bar.
     */
    private int lastInsertionIndex(Line line) {
        var lastIndex = line.elementCount() - 1;

        return isBarBeforeCautionaryAt(lastIndex, line) ? lastIndex : line.effectiveElementCount();
    }

    private double besideElementsXSs(int insertionIndex, StaffElement previewElement, Line line) {
        // The bar that closes the line is no neighbor for spacing the preview, however far it stands
        // from the music.
        var lastInsertionIndex = lastInsertionIndex(line);

        if (lastInsertionIndex == 0) {
            return insertion(0, previewElement, line).insertedElementXSs();
        }

        if (insertionIndex == 0) {
            var firstColumn = layoutResult.requireElementColumn(line.getElement(0));
            return firstColumn.getXSs() - PREVIEW_BEFORE_FIRST_OFFSET_SS;
        }

        if (insertionIndex >= lastInsertionIndex) {
            var lastElement = line.getElement(lastInsertionIndex - 1);
            var lastColumn = layoutResult.requireElementColumn(lastElement);
            var insertion = insertion(lastInsertionIndex, previewElement, line);
            var insertionColumn = insertion.measuredLine().columns().get(lastInsertionIndex);
            var naturalXSs = insertion.insertedElementXSs();

            // The line can already be visually full — its committed elements compressed to fit —
            // so the preview's default spacing can overrun what room is actually left. Splitting the
            // remaining room between the last real element and the boundary reads as the preview
            // floating past the end of the line, rather than pinned flush against the boundary.
            var boundarySs = endOfInsertionRoomXSs(previewElement, line);

            if (naturalXSs + insertionColumn.getRightExtentSs() > boundarySs) {
                // The room starts at the last element's drawn right edge, measured the same way as
                // the between-elements case below: past the glyph, but not past its flag or dots.
                return centeredInRoomSs(
                    lastColumn.getXSs() + lastElement.getGlyphWidthSs(), boundarySs, previewElement);
            }

            return naturalXSs;
        }

        var prevElement = line.getElement(insertionIndex - 1);
        var prevColumn = layoutResult.requireElementColumn(prevElement);
        var currColumn = layoutResult.requireElementColumn(line.getElement(insertionIndex));

        // The room runs from the previous element's drawn right edge to the next element's origin,
        // which is that element's drawn left edge. Extents are deliberately not consulted: a flag,
        // dot or accidental does not shrink the room, but the glyphs themselves do — starting the
        // room at the previous element's own origin would center the preview over that element's
        // notehead rather than in the space beside it. The width is the element's, not
        // its type's: a mid-line key change's type width is only a one-accidental floor, so the
        // room would otherwise start inside the signature and the marker land on its accidentals.
        var roomStartSs = prevColumn.getXSs() + prevElement.getGlyphWidthSs();

        return centeredInRoomSs(roomStartSs, currColumn.getXSs(), previewElement);
    }

    /** @return the X of the barline that closes the line, or of the staff's right margin */
    private double endOfInsertionRoomXSs(StaffElement previewElement, Line line) {
        var lastInsertionIndex = lastInsertionIndex(line);

        if (line.elementCount() > lastInsertionIndex) {
            return layoutResult.requireElementColumn(line.getElement(lastInsertionIndex)).getXSs();
        }

        // A bar takes the place of the barline that the cautionary draws, so it is not kept off it.
        return layoutResult.cautionaryPlacement() instanceof CautionaryKeySignature.Placement.WithBarLine withBarLine
            && !previewElement.getType().isBar()
            ? withBarLine.barLineXSs()
            : line.getSong().getLineWidthSs().value();
    }

    private InsertionSpacingCalculator.InsertionResult insertion(int index, StaffElement element, Line line) {
        return InsertionSpacingCalculator.calculateInsertion(
            ProjectedEdit.inserting(line, index, List.of(element)), layoutResult);
    }

    /**
     * A preview wider than the room straddles it equally. The width centered is the element's own
     * drawn width, not its column's spacing footprint.
     */
    private static double centeredInRoomSs(double roomStartSs, double roomEndSs, StaffElement previewElement) {
        var previewWidthSs = previewElement.getGlyphWidthSs();
        return roomStartSs + (roomEndSs - roomStartSs - previewWidthSs) / 2;
    }
}
