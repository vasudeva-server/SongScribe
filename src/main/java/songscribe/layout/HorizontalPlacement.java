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

import songscribe.dom.StaffElement;

/** Where the columns of one line stand: spaced, pinned and nudged. */
final class HorizontalPlacement {

    private final HorizontalNudges nudges;
    private final StaffFit staffFit;
    private final @Nullable StaffElement pinnedElement;
    private final CautionaryKeySignature.@Nullable Placement cautionaryPlacement;

    private HorizontalPlacement(
        HorizontalNudges nudges,
        StaffFit staffFit,
        @Nullable StaffElement pinnedElement,
        CautionaryKeySignature.@Nullable Placement cautionaryPlacement) {

        this.nudges = nudges;
        this.staffFit = staffFit;
        this.pinnedElement = pinnedElement;
        this.cautionaryPlacement = cautionaryPlacement;
    }

    /** A line spaced and pinned, whose nudges are still to be applied. */
    private record SpacedColumns(
        StaffFit staffFit,
        @Nullable StaffElement pinnedElement,
        @Nullable CautionaryKeySignature cautionary) {}

    /**
     * @effects writes the spaced X and the nudge of each column of {@code lineColumns}
     */
    static HorizontalPlacement of(LineColumns lineColumns) {
        var spaced = space(lineColumns);
        var staffFit = spaced.staffFit();
        var cautionary = spaced.cautionary();

        // The nudges limit a broken tie by what stands before they are applied.
        var spacedTieLimits = LineCrossingLimits.forTies(
            new StaffHeader(lineColumns.line().getRunningKey()),
            lineColumns,
            place(cautionary, lineColumns, staffFit));
        var nudges = HorizontalNudges.of(lineColumns, spacedTieLimits);
        nudges.apply();

        // On a line that overflows, the cautionary follows the content, which a nudge can move.
        return new HorizontalPlacement(
            nudges, staffFit, spaced.pinnedElement(), place(cautionary, lineColumns, staffFit));
    }

    HorizontalNudges nudges() {
        return nudges;
    }

    StaffFit staffFit() {
        return staffFit;
    }

    /**
     * @return the bar that stands at the end of the staff, or in front of the accidentals there,
     *     whatever the gap before it; {@code null} when the gaps place every element, as they do on
     *     each line that overflows the staff
     */
    @Nullable StaffElement pinnedElement() {
        return pinnedElement;
    }

    /** @return {@code null} when the line draws none */
    CautionaryKeySignature.@Nullable Placement cautionaryPlacement() {
        return cautionaryPlacement;
    }

    private static SpacedColumns space(LineColumns lineColumns) {
        var columns = lineColumns.columns();
        var line = lineColumns.line();

        // An empty line has no chain to solve and
        // falls straight through to the shared passes of the layout, which all resolve to no-ops or
        // natural zeros on empty columns. It deliberately gets no special-cased layout: the
        // extents feed inter-line spacing, so a line that invents content extents it does
        // not have spaces itself as if it held that content.
        if (columns.isEmpty()) {
            return new SpacedColumns(StaffFit.WITHIN_STAFF, null, CautionaryKeySignature.from(line));
        }

        var solution = HorizontalSpacingCalculator.solveLine(columns, line);
        var gapLengthsSs = solution.gapLengthsSs();
        columns.getFirst().setSpacedXSs(solution.firstXSs());

        for (var i = 1; i < columns.size(); i++) {
            columns.get(i).setSpacedXSs(columns.get(i - 1).getSpacedXSs() + gapLengthsSs[i - 1]);
        }

        var pinnedElement = pinLastColumn(columns.getLast(), solution.pin());

        return new SpacedColumns(solution.staffFit(), pinnedElement, solution.cautionary());
    }

    private static @Nullable StaffElement pinLastColumn(
        ElementColumn lastColumn, HorizontalSpacingCalculator.LastColumnPin pin) {

        return switch (pin) {
            case HorizontalSpacingCalculator.LastColumnPin.BarBeforeCautionary bar -> pinAt(lastColumn, bar.xSs());
            case HorizontalSpacingCalculator.LastColumnPin.SongTerminal terminal ->
                pinAt(lastColumn, terminal.xSs());
            case HorizontalSpacingCalculator.LastColumnPin.Unpinned _ -> null;
        };
    }

    private static StaffElement pinAt(ElementColumn lastColumn, double xSs) {
        lastColumn.setSpacedXSs(xSs);

        return lastColumn.getElement();
    }

    private static CautionaryKeySignature.@Nullable Placement place(
        @Nullable CautionaryKeySignature cautionary, LineColumns lineColumns, StaffFit staffFit) {

        return cautionary == null ? null : cautionary.placeIn(lineColumns, staffFit);
    }
}
