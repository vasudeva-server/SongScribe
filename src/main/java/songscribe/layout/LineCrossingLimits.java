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
 * Where a tie, a hyphen or a melisma line that crosses a line break stops on one line, so that all of
 * them stop in the same place.
 *
 * @param entryXSs where a tie or a melisma line that enters through the line's left edge begins,
 *                 clear of the staff header
 * @param exitXSs  where a mark that exits through the line's right edge stops: the left edge of the
 *                 barline in front of a cautionary key signature, or of a closing barline or repeat
 *                 that stands flush with the end of the staff, and the staff's right margin otherwise.
 *                 A breath mark never stops one
 */
public record LineCrossingLimits(double entryXSs, double exitXSs) {

    /**
     * From the staff header's right edge to a mark that enters the line. Not a LilyPond port, which
     * puts a tie as close to the header as to a notehead.
     */
    static final double HEADER_GAP_SS = 0.75;

    /** Absorbs the spring solve's rounding, nothing more. */
    private static final double FLUSH_RIGHT_TOLERANCE_SS = 0.01;

    /**
     * @param columns    at their final X
     * @param cautionary {@code null} when the line draws none
     */
    static LineCrossingLimits of(
        StaffHeader header,
        LineColumns columns,
        CautionaryKeySignature.@Nullable Placement cautionary) {

        return new LineCrossingLimits(
            header.rightEdgeXSs() + HEADER_GAP_SS, exitXSs(columns, cautionary));
    }

    private static double exitXSs(
        LineColumns lineColumns, CautionaryKeySignature.@Nullable Placement cautionary) {

        if (cautionary instanceof CautionaryKeySignature.Placement.WithBarLine withBarLine) {
            return withBarLine.barLineXSs();
        }

        var line = lineColumns.line();
        var elementCount = line.elementCount();
        var lineWidthSs = line.getSong().getLineWidthSs().value();

        if (elementCount == 0) {
            return lineWidthSs;
        }

        var lastElement = line.getElement(elementCount - 1);

        if (!lastElement.getType().isBar()) {
            return lineWidthSs;
        }

        var lastColumn = lineColumns.require(lastElement);
        var isFlushRight = lastColumn.getRightEdgeXSs() >= lineWidthSs - FLUSH_RIGHT_TOLERANCE_SS;

        return cautionary != null || isFlushRight ? lastColumn.getXSs() : lineWidthSs;
    }
}
