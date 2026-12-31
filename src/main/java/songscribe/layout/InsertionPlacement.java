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

import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.ProvisionalStamps;
import songscribe.dom.StaffElement;

/**
 * Where one inserted element goes on its line, and whether the line then fits.
 * <p>
 * Pure measurement: the line and the elements of the edit are left as they were. The verdict is that
 * of the committed layout, so an edit that {@linkplain #fits() fits} always lays out. It does not fit
 * only when even full compression to every gap's strut overflows the margin.
 */
public final class InsertionPlacement {

    private final double xSs;
    private final double shiftForSubsequentElementsSs;
    private final boolean fits;
    private final ElementColumn column;

    private InsertionPlacement(
        double xSs, double shiftForSubsequentElementsSs, boolean fits, ElementColumn column) {

        this.xSs = xSs;
        this.shiftForSubsequentElementsSs = shiftForSubsequentElementsSs;
        this.fits = fits;
        this.column = column;
    }

    /**
     * @param layout the line's layout as it stands
     * @param index  at or before the line's effective end
     * @invariant on a line with room to spare, {@link #xSs()} is the X that the committed layout gives
     *     the inserted element, for as long as the elements in front of it stay where they are
     * @invariant on a line with room to spare, {@link #shiftForSubsequentElementsSs()} is how far to the
     *     right the committed layout moves the first element behind the inserted one that is on the line
     *     already, for as long as the elements in front of the inserted one stay where they are. A
     *     barline that the song adds between the two ({@link songscribe.dom.LineStarts}) counts in the
     *     distance. It is 0 when that element would move left, when the layout
     *     {@linkplain LayoutResult#isPinnedAtStaffEnd pins} it at the end of the staff, and when there
     *     is none. The elements farther right can move by another distance
     */
    public static InsertionPlacement of(LayoutResult layout, int index, StaffElement element) {
        var line = layout.lineColumns().line();
        return measure(ProjectedEdit.inserting(line, index, List.of(element)).settled(), layout);
    }

    /**
     * As {@link #of}, for the host that a waiting grace note joins.
     *
     * @param layout the layout, as it stands, of the line that the grace note is on
     * @param host   in no line
     */
    public static InsertionPlacement ofHost(LayoutResult layout, ProvisionalInsertion grace, StaffElement host) {
        return measure(grace.projectedPairing(host), layout);
    }

    private static InsertionPlacement measure(ProjectedEdit edit, LayoutResult layout) {
        var projectedLine = edit.projectedLine();
        var insertIndex = edit.settledIndex();
        MeasuredLine measuredLine;

        // The projection measures a tie by the pitches of its notes, and a note not yet on a line
        // can have none.
        try (var _ = new ProvisionalStamps(edit.walk())) {
            measuredLine = MeasuredLine.from(edit, layout.lyricMeasurement());
        }

        // Layout pins the terminal barline flush right, so the insertion does not shift it.
        var columns = measuredLine.columns().subList(0, projectedLine.effectiveElementCount());
        var solution = measuredLine.solve();
        var springs = solution.springs();

        // Measured from where spacing put the left neighbor, not from where it is drawn: the
        // committed layout adds a stored offset to its own element only.
        double xSs;

        if (insertIndex == columns.size() - 1
            && solution.pin() instanceof HorizontalSpacingCalculator.LastColumnPin.BarBeforeCautionary bar) {
            xSs = bar.xSs();
        } else if (insertIndex == 0) {
            xSs = solution.firstXSs();
        } else {
            // The live element, because the projection can hold a copy of it that is in no layout.
            var previousElement = edit.line().getElement(edit.landingIndex() - 1);
            xSs = layout.spacedXSs(previousElement) + springs.get(insertIndex - 1).naturalLengthSs();
        }

        var shiftSs = 0.0;
        var requiredXSs = xSs;

        for (var index = insertIndex + 1; index < columns.size(); index++) {
            requiredXSs += springs.get(index - 1).naturalLengthSs();
            var elementOnLine = projectedLine.lineElementAt(index);

            // Null for a barline that the song adds behind the inserted element, which is in no layout.
            if (elementOnLine != null) {
                // Never negative: a gap that is already wide enough stays as it is.
                shiftSs = Math.max(0, requiredXSs - layout.spacedXSs(elementOnLine));
                break;
            }
        }

        return new InsertionPlacement(
            xSs, shiftSs, solution.staffFit() == StaffFit.WITHIN_STAFF, measuredLine.columns().get(insertIndex));
    }

    /** The X of the inserted element's origin. */
    public double xSs() {
        return xSs;
    }

    /**
     * How far the next element of the line behind the inserted one moves to the right, under the
     * condition that {@link #of} states; never negative.
     */
    public double shiftForSubsequentElementsSs() {
        return shiftForSubsequentElementsSs;
    }

    public boolean fits() {
        return fits;
    }

    /**
     * The column holds the inserted element as the edit projects it, and is in no layout: its X is not
     * where the element goes, which is {@link #xSs()}.
     */
    public ElementColumn column() {
        return column;
    }
}
