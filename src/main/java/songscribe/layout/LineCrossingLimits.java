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

/**
 * Where a tie, a hyphen or a melisma line that crosses a line break begins and stops on one line.
 *
 * <p>A mark that exits a line stops at the barline in front of a cautionary key signature, at a closing
 * barline or repeat that stands flush with the end of the staff, and at the staff's right margin
 * otherwise. A breath mark never stops one. In front of a cautionary, every mark stops in the same
 * place, {@link #CAUTIONARY_GAP_SS} from the barline. At the end of a line with no cautionary, a tie
 * keeps the gap that it keeps to a notehead, and a hyphen and a melisma line keep none.
 *
 * @param entryXSs   where a tie or a melisma line that enters through the line's left edge begins,
 *                   {@value #HEADER_GAP_SS} staff spaces right of the staff header; a melisma line
 *                   that would be shorter than {@link LyricWidths#MIN_MELISMA_LENGTH_SS} from there
 *                   begins left of it
 * @param exitXSs    where a mark that exits through the line's right edge stops, its gap to the barline
 *                   or the margin included
 * @param exitAnchor what {@code exitXSs} is positioned from. When it is {@link LineEndAnchor#MUSIC},
 *                   {@code exitXSs} holds only while no note moves
 */
public record LineCrossingLimits(double entryXSs, double exitXSs, LineEndAnchor exitAnchor) {

    /**
     * From the staff header's right edge to a mark that enters the line. Not a LilyPond port, which
     * puts a tie as close to the header as to a notehead.
     */
    public static final double HEADER_GAP_SS = 1.0;

    /** From a mark that exits the line to the barline in front of a cautionary. */
    public static final double CAUTIONARY_GAP_SS = 0.25;

    private static final double NO_GAP_SS = 0.0;

    /** Absorbs the spring solve's rounding, nothing more. */
    private static final double FLUSH_RIGHT_TOLERANCE_SS = 0.01;

    /**
     * @param columns             the limits are those of the columns as they stand, which can be before the
     *                            sideways offsets of their elements are applied
     * @param cautionaryPlacement {@code null} when the line draws none. A tie then stops
     *                            {@value TieLayout#NOTE_HEAD_GAP_SS} staff space before the end of the line
     */
    static LineCrossingLimits forTies(
        StaffHeader header,
        LineColumns columns,
        CautionaryKeySignature.@Nullable Placement cautionaryPlacement
    ) {

        return of(header, columns, cautionaryPlacement, TieLayout.NOTE_HEAD_GAP_SS);
    }

    /**
     * @param columns             at their final X
     * @param cautionaryPlacement {@code null} when the line draws none
     */
    static LineCrossingLimits forLyrics(
        StaffHeader header,
        LineColumns columns,
        CautionaryKeySignature.@Nullable Placement cautionaryPlacement
    ) {

        return of(header, columns, cautionaryPlacement, NO_GAP_SS);
    }

    /** @param lineEndGapSs how far the mark stays from the end of a line that draws no cautionary */
    private static LineCrossingLimits of(
        StaffHeader header,
        LineColumns lineColumns,
        CautionaryKeySignature.@Nullable Placement cautionaryPlacement,
        double lineEndGapSs) {

        var entryXSs = header.rightEdgeXSs() + HEADER_GAP_SS;

        return switch (cautionaryPlacement) {
            case CautionaryKeySignature.Placement.WithBarLine withBarLine -> new LineCrossingLimits(
                entryXSs, withBarLine.barLineXSs() - CAUTIONARY_GAP_SS, withBarLine.anchor());
            // The barline is an element of the line, and no file gives a barline a sideways offset.
            case CautionaryKeySignature.Placement.AccidentalsOnly _ -> new LineCrossingLimits(
                entryXSs, lineColumns.columns().getLast().getXSs() - CAUTIONARY_GAP_SS, LineEndAnchor.STAFF);
            case null -> new LineCrossingLimits(
                entryXSs, lineEndXSs(lineColumns) - lineEndGapSs, LineEndAnchor.STAFF);
        };
    }

    private static double lineEndXSs(LineColumns lineColumns) {
        var columns = lineColumns.columns();
        var lineWidthSs = lineColumns.line().getSong().getLineWidthSs().value();

        if (columns.isEmpty()) {
            return lineWidthSs;
        }

        var lastColumn = columns.getLast();
        var endsInFlushBar = lastColumn.getElement().getType().isBar()
            && lastColumn.getRightEdgeXSs() >= lineWidthSs - FLUSH_RIGHT_TOLERANCE_SS;

        return endsInFlushBar ? lastColumn.getXSs() : lineWidthSs;
    }
}
