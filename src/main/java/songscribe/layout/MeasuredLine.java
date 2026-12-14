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

import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProjectedLine;

/**
 * A line measured as an edit will leave it, ready for the solve that the committed layout runs.
 *
 * @param columns one per element, the terminal barline included
 */
public record MeasuredLine(Line line, List<ElementColumn> columns, LineKeys keys) {

    public MeasuredLine {
        columns = List.copyOf(columns);
    }

    /**
     * @param nextLineStartKey the key the next line starts in once the edit lands; null when the
     *                         line is its song's last line
     */
    public static MeasuredLine of(
        ProjectedLine projectedLine, @Nullable Key nextLineStartKey, LyricMeasurement lyricMeasurement) {

        return new MeasuredLine(
            projectedLine.line(),
            new ElementColumnBuilder(lyricMeasurement).buildColumns(projectedLine),
            LineKeys.of(projectedLine, nextLineStartKey));
    }

    public static MeasuredLine of(ProjectedEdit edit, LyricMeasurement lyricMeasurement) {
        return of(edit.projectedLine(), edit.nextLineStartKey(), lyricMeasurement);
    }

    /**
     * Only a line that overflows with every gap at its narrowest does not fit. A line with no
     * elements always fits.
     */
    public boolean fitsWithinLine(double staffRightMarginSs) {
        return columns.isEmpty()
            || !HorizontalSpacingCalculator.solveLine(columns, line, staffRightMarginSs, keys).isInfeasible();
    }
}
