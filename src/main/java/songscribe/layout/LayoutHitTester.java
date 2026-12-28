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

import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;

/**
 * Answers "what is under the mouse?" against a finished {@link LayoutResult}. Use it only while the
 * line holds the elements that the result lays out.
 */
public final class LayoutHitTester {

    private final LayoutResult layoutResult;
    private final Line line;

    public LayoutHitTester(LayoutResult layoutResult) {
        this.layoutResult = layoutResult;
        line = layoutResult.lineColumns().line();
    }

    /**
     * @return in the header of the line, the key of that line, whether or not the line has a key of its
     *     own; on a key change inside the line, that key change; on the accidentals of the cautionary
     *     at the end of the line, the key of the <em>next</em> line, because that is the change it
     *     draws; {@code null} everywhere else, the barline in front of the cautionary included
     */
    public @Nullable KeyEditTarget hitTestKeyEdit(double mouseXSs) {
        var headerLine = hitTestHeaderKeyEdit(mouseXSs);

        if (headerLine != null) {
            return new KeyEditTarget.LineKey(headerLine);
        }

        var midLineKeyChange = hitTestMidLineKeyEdit(mouseXSs);

        if (midLineKeyChange != null) {
            return new KeyEditTarget.MidLine(midLineKeyChange);
        }

        var cautionaryLine = hitTestCautionaryKeyEdit(mouseXSs);

        return cautionaryLine == null ? null : new KeyEditTarget.LineKey(cautionaryLine);
    }

    /**
     * @return the line that this result lays out; {@code null} when {@code mouseXSs} falls outside
     *         the header
     */
    private @Nullable Line hitTestHeaderKeyEdit(double mouseXSs) {
        return layoutResult.staffHeader().containsXSs(mouseXSs) ? line : null;
    }

    /**
     * The target is the run of accidentals and not the barline ahead of it, so clicking the
     * line's own barline still selects that element.
     *
     * @return the line after the one that this result lays out; {@code null} when no cautionary
     *         is drawn or {@code mouseXSs} falls outside its accidentals
     */
    private @Nullable Line hitTestCautionaryKeyEdit(double mouseXSs) {
        var cautionaryPlacement = layoutResult.cautionaryPlacement();

        if (cautionaryPlacement == null || !cautionaryPlacement.accidentalsContainXSs(mouseXSs)) {
            return null;
        }

        return line.getSong().getLine(line.index() + 1);
    }

    /**
     * @return {@code null} when {@code mouseXSs} does not fall within a mid-line key signature's
     *         column
     */
    private @Nullable KeyChangeElement hitTestMidLineKeyEdit(double mouseXSs) {
        var index = findElementAtXSs(mouseXSs);

        if (index == null) {
            return null;
        }

        var element = line.getElement(index);
        return element instanceof KeyChangeElement keyChange ? keyChange : null;
    }

    private @Nullable Integer findElementAtXSs(double mouseXSs) {
        // The columns are not always in order of X, because a stored offset can move a note past the next
        // one, so a column that starts right of the mouse does not end the search.
        for (var i = 0; i < line.elementCount(); i++) {
            var column = layoutResult.requireElementColumn(line.getElement(i));

            if (mouseXSs >= column.getXSs() && mouseXSs <= column.getRightEdgeXSs()) {
                return i;
            }
        }

        return null;
    }

    /**
     * @return the index of the element under {@code mouseXSs}, as {@link #previewSlotAt} defines it; 0
     *     left of the first element; between two elements, the index of the second one; right of the
     *     last element in front of the line-closing bar, the index of that bar, or the element
     *     count when the line has no line-closing bar
     * @invariant the index is never past the line-closing bar
     */
    public int findInsertionIndex(double mouseXSs) {
        var elementAtX = findElementAtXSs(mouseXSs);

        if (elementAtX != null && elementAtX < layoutResult.lastInsertionIndex()) {
            return elementAtX;
        }

        return insertionIndexOffElements(mouseXSs);
    }

    /** @param mouseXSs an X that is over no element in front of the line-closing bar */
    private int insertionIndexOffElements(double mouseXSs) {
        var lastInsertionIndex = layoutResult.lastInsertionIndex();

        if (lastInsertionIndex == 0) {
            return 0;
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
     * A pointer over an element is on it; anywhere else it is beside the elements, at
     * {@link #findInsertionIndex}.
     * <p>
     * Only X decides whether the pointer is over an element. The area of an element reaches from its
     * origin over its flag, its dots and the room for a fall, and an accidental in front of it is not
     * part of it.
     * <p>
     * On an overlap the lower index wins: a grace note's column can overlap its host's, and the
     * grace note precedes its host.
     */
    public PreviewSlot previewSlotAt(double mouseXSs) {
        var elementIndex = findElementAtXSs(mouseXSs);

        return elementIndex == null
            ? new PreviewSlot.Beside(insertionIndexOffElements(mouseXSs))
            : new PreviewSlot.OnElement(elementIndex);
    }

}
