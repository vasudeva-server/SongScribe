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

/**
 * Where the columns of one line stand.
 *
 * @param pinnedElement       the bar that stands at the end of the staff, or in front of the accidentals
 *                            there, whatever the gap before it; {@code null} when the gaps place every
 *                            element, as they do on each line that overflows the staff
 * @param cautionaryPlacement {@code null} when the line draws none
 * @param enteringLyricMark   the mark into this line that it was placed with
 */
record HorizontalPlacement(
    LineColumns lineColumns,
    StaffHeader staffHeader,
    StaffFit staffFit,
    @Nullable StaffElement pinnedElement,
    CautionaryKeySignature.@Nullable Placement cautionaryPlacement,
    LyricLayoutBuilder.EnteringMark enteringLyricMark) {

    /**
     * A placement that spacing made.
     *
     * @param nudges those applied to the columns of {@code placement}
     */
    record Placed(HorizontalPlacement placement, HorizontalNudges nudges) {}

    /** What the spacing and the pinning of a line leave. No nudge changes it. */
    private record SpacedLine(
        StaffHeader staffHeader,
        StaffFit staffFit,
        @Nullable StaffElement pinnedElement,
        @Nullable CautionaryKeySignature cautionary) {

        /** @return the place that fits the columns as they stand, or {@code null} when the line draws none */
        CautionaryKeySignature.@Nullable Placement placeCautionary(LineColumns lineColumns) {
            return cautionary == null ? null : cautionary.placeIn(lineColumns, staffFit);
        }
    }

    /**
     * The columns of {@code lineColumns} stand at their final X when this returns.
     *
     * @param widths            those that the lyrics of {@code lineColumns} were measured with
     * @param enteringLyricMark the mark into this line that the line before gives
     */
    static Placed of(
        LineColumns lineColumns, LyricWidths widths, LyricLayoutBuilder.EnteringMark enteringLyricMark) {

        var spacedLine = space(lineColumns);
        var staffHeader = spacedLine.staffHeader();

        // The nudges limit a broken tie and a broken melisma by what stands before they are applied.
        var spacedCautionary = spacedLine.placeCautionary(lineColumns);
        var spacedTieLimits = LineCrossingLimits.forTies(staffHeader, lineColumns, spacedCautionary);
        var spacedLyricLimits = LineCrossingLimits.forLyrics(staffHeader, lineColumns, spacedCautionary);
        var lyricRoom = new HorizontalNudges.LyricRoom(
            new LyricLayoutBuilder.LineEdges(enteringLyricMark, spacedLyricLimits), widths);
        var nudges = HorizontalNudges.of(lineColumns, spacedTieLimits, lyricRoom);
        nudges.apply();

        // On a line that overflows, the cautionary follows the content, which a nudge can move.
        var placement = new HorizontalPlacement(
            lineColumns,
            staffHeader,
            spacedLine.staffFit(),
            spacedLine.pinnedElement(),
            spacedLine.placeCautionary(lineColumns),
            enteringLyricMark);

        return new Placed(placement, nudges);
    }

    /** @return a new placement, with columns of its own; everything else stays where it is */
    HorizontalPlacement displacedBy(ColumnDisplacement displacement) {
        return new HorizontalPlacement(
            lineColumns.displacedBy(displacement),
            staffHeader,
            staffFit,
            pinnedElement,
            cautionaryPlacement,
            enteringLyricMark);
    }

    LineCrossingLimits tieLimits() {
        return LineCrossingLimits.forTies(staffHeader, lineColumns, cautionaryPlacement);
    }

    LyricLayoutBuilder.LineEdges lyricEdges() {
        return new LyricLayoutBuilder.LineEdges(
            enteringLyricMark, LineCrossingLimits.forLyrics(staffHeader, lineColumns, cautionaryPlacement));
    }

    private static SpacedLine space(LineColumns lineColumns) {
        var columns = lineColumns.columns();
        var line = lineColumns.line();

        // An empty line has no chain to solve and
        // falls straight through to the shared passes of the layout, which all resolve to no-ops or
        // natural zeros on empty columns. It deliberately gets no special-cased layout: the
        // extents feed inter-line spacing, so a line that invents content extents it does
        // not have spaces itself as if it held that content.
        if (columns.isEmpty()) {
            return new SpacedLine(
                new StaffHeader(line.getRunningKey()),
                StaffFit.WITHIN_STAFF,
                null,
                CautionaryKeySignature.from(line));
        }

        var solution = HorizontalSpacingCalculator.solveLine(columns, line);
        var gapLengthsSs = solution.gapLengthsSs();
        columns.getFirst().setSpacedXSs(solution.firstXSs());

        for (var i = 1; i < columns.size(); i++) {
            columns.get(i).setSpacedXSs(columns.get(i - 1).getSpacedXSs() + gapLengthsSs[i - 1]);
        }

        var pinnedElement = pinLastColumn(columns.getLast(), solution.pin());

        return new SpacedLine(
            solution.staffHeader(), solution.staffFit(), pinnedElement, solution.cautionary());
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
}
