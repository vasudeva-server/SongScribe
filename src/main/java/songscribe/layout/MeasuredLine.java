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

import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProjectedLine;

/** A line measured as an edit will leave it, ready for the solve that the committed layout runs. */
public final class MeasuredLine {

    private final Line line;
    private final List<ElementColumn> columns;
    private final LineKeys keys;

    private MeasuredLine(Line line, List<ElementColumn> columns, LineKeys keys) {
        this.line = line;
        this.columns = List.copyOf(columns);
        this.keys = keys;
    }

    /** One per element, the terminal barline included. */
    public List<ElementColumn> columns() {
        return columns;
    }

    /**
     * Precondition: each note that the edit reaches already holds the accidental state that the edit
     * gives it.
     */
    public static MeasuredLine from(ProjectedLine projectedLine, LyricMeasurement lyricMeasurement) {
        return new MeasuredLine(
            projectedLine.line(),
            new ElementColumnBuilder(lyricMeasurement).buildColumns(projectedLine),
            LineKeys.from(projectedLine));
    }

    /** As {@link #from(ProjectedLine, LyricMeasurement)}, for the line that the edit is made on. */
    public static MeasuredLine from(ProjectedEdit edit, LyricMeasurement lyricMeasurement) {
        return from(edit.projectedLine(), lyricMeasurement);
    }

    /** The line must hold at least one column. */
    public HorizontalSpacingCalculator.LineSolution solve() {
        return HorizontalSpacingCalculator.solveLine(columns, line, keys);
    }

    /**
     * Judged against the line width of the line's song. Only a line that overflows with every gap at
     * its narrowest does not fit. A line with no elements always fits.
     */
    public boolean fits() {
        return columns.isEmpty() || solve().staffFit() == StaffFit.WITHIN_STAFF;
    }
}
