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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Answers "what is under the mouse?" and where an inserted preview element is drawn, against a
 * finished {@link LayoutResult}. Call the delegating methods on the result rather than
 * constructing this directly.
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
        return HorizontalSpacingCalculator.isWithinHeaderXSs(mouseXSs, line) ? line : null;
    }

    /**
     * Returns the line the cautionary key change at the end of {@code line} would edit — the line
     * <em>following</em> {@code line}, not {@code line} itself.
     * <p>
     * The target is the run of accidentals and not the barline ahead of it, so clicking the
     * line's own barline still selects that element.
     *
     * @return {@code null} when no cautionary is drawn or {@code mouseXSs} falls outside its
     *         drawn run of accidentals
     */
    public @Nullable Line hitTestCautionaryKeyEdit(double mouseXSs, Line line) {
        var cautionary = CautionaryKeySignature.from(line);

        if (cautionary == null) {
            return null;
        }

        var song = line.getSong();
        var startXSs = cautionary.placeIn(
            layoutResult.overflowsStaffWidth(), layoutResult.contentRightEdgeSs(), song.getLineWidthSs().value()
        ).accidentalsXSs();

        if (mouseXSs < startXSs || mouseXSs > startXSs + cautionary.accidentalsWidthSs()) {
            return null;
        }

        return song.getLine(line.index() + 1);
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
     * Indexes 0 to elementCount-1 are over an existing element (replacement); elementCount is
     * after the last element (append).
     * <p>
     * {@code line} must be the line that this result lays out, as it is now.
     */
    public int findInsertionIndex(double mouseXSs, Line line) {
        // Exclude the auto-maintained terminal: insertions always occur before it,
        // and the gap between the last real element and the barline should behave as
        // "after the last element" rather than a between-elements midpoint.
        var elementCount = line.effectiveElementCount();

        if (elementCount == 0) {
            return 0;
        }

        var elementAtX = findElementAtXSs(mouseXSs, line);

        if (elementAtX != null && elementAtX < elementCount) {
            return elementAtX;
        }

        var firstColumn = layoutResult.requireElementColumn(line.getElement(0));

        if (mouseXSs < firstColumn.getXSs()) {
            return 0;
        }

        var lastColumn = layoutResult.requireElementColumn(line.getElement(elementCount - 1));

        if (mouseXSs > lastColumn.getRightEdgeXSs()) {
            return elementCount;
        }

        for (var i = 0; i < elementCount - 1; i++) {
            var currentColumn = layoutResult.requireElementColumn(line.getElement(i));
            var nextColumn = layoutResult.requireElementColumn(line.getElement(i + 1));

            var currentRight = currentColumn.getRightEdgeXSs();
            var nextLeft = nextColumn.getXSs();

            if (mouseXSs > currentRight && mouseXSs < nextLeft) {
                return i + 1;
            }
        }

        return elementCount;
    }

    /**
     * {@code line} must be the line that this result lays out, as it is now.
     * <p>
     * While the mouse is over an element, the final barline included, the preview is placed on that
     * element, whatever {@code insertionIndex} is. The invariants hold while it is over none.
     *
     * @return the X of the preview element's origin
     * @invariant after the last element of a line that has room to spare, the X is where the
     *            committed layout puts the element
     * @invariant when the element does not fit after the last element, it is centered in the room
     *            between the last element and the final barline, or the end of the staff when the
     *            line has none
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
     * @invariant after the last element of a line that has room to spare, the X is where the
     *            committed layout puts the element
     * @invariant when the element does not fit after the last element, it is centered in the room
     *            between the last element and the final barline, or the end of the staff when the
     *            line has none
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
                // For the terminal, right-align the preview to the terminal's right edge
                // so a wider replacement (e.g. REPEAT_RIGHT replacing FINAL_DOUBLE_BARLINE)
                // doesn't overflow the staff boundary.
                if (line.isTerminalAt(i)) {
                    return rightEdgeXSs
                        - ElementColumnBuilder.calculateRightExtentSs(previewElement, Beaming.UNBEAMED);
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

    private double besideElementsXSs(int insertionIndex, StaffElement previewElement, Line line) {
        // Exclude the auto-maintained terminal from positioning decisions —
        // it sits at the line's right edge and must not be treated as a real
        // neighbor for spacing the preview.
        var elementCount = line.effectiveElementCount();

        if (elementCount == 0) {
            return firstElementXSs(offLineColumn(previewElement), line);
        }

        if (insertionIndex == 0) {
            var firstColumn = layoutResult.requireElementColumn(line.getElement(0));
            return firstColumn.getXSs() - PREVIEW_BEFORE_FIRST_OFFSET_SS;
        }

        if (insertionIndex >= elementCount) {
            var lastElement = line.getElement(elementCount - 1);
            var lastColumn = layoutResult.requireElementColumn(lastElement);
            var insertionColumn = offLineColumn(previewElement);

            var song = line.getSong();

            // The whole line is measured, not the last pair alone, because the lyrics of any gap
            // widen every gap of the line.
            var columns = new ArrayList<ElementColumn>(elementCount + 1);

            for (var i = 0; i < elementCount; i++) {
                columns.add(layoutResult.requireElementColumn(line.getElement(i)));
            }

            columns.add(insertionColumn);

            var naturalXSs = lastColumn.getXSs()
                + HorizontalSpacingCalculator.buildIdealSprings(columns, line).getLast().naturalLengthSs();

            // The line can already be visually full — its committed elements compressed to fit —
            // so the preview's default spacing can overrun what room is actually left. The nearest
            // hard boundary is the auto-maintained terminal (excluded from elementCount above) when
            // the line has one, otherwise the staff margin itself. Splitting the remaining room
            // between the last real element and that boundary reads as the preview floating past
            // the end of the line, rather than pinned flush against the boundary.
            var boundarySs = line.elementCount() > elementCount
                ? layoutResult.requireElementColumn(line.getElement(elementCount)).getXSs()
                : song.getLineWidthSs().value();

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

    /**
     * Where {@link InsertionSpacingCalculator#calculateInsertion} puts the element when it is the
     * line's first, so the preview keeps the first-note gap to its accidental as the committed note
     * does.
     */
    private static double firstElementXSs(ElementColumn previewColumn, Line line) {
        return HorizontalSpacingCalculator.calculateAnchorXSs(List.of(previewColumn), line);
    }

    private ElementColumn offLineColumn(StaffElement element) {
        return new ElementColumnBuilder(layoutResult.lyricMeasurement()).buildOffLineColumn(element);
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
