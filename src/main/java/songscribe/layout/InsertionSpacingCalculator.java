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
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalStamps;
import songscribe.dom.Slide;
import songscribe.dom.StaffElement;

/**
 * Spacing calculations for an edit of a line's elements, answering where an inserted element goes
 * and whether the line still fits, without committing to a full relayout.
 * <p>
 * Pure measurement: the line and the elements of the edit are left as they were. The verdict is that
 * of the committed layout, so an edit this accepts always lays out. An edit is refused only when
 * even full compression to every gap's strut overflows the margin.
 */
public final class InsertionSpacingCalculator {

    /**
     * @param shiftForSubsequentElementsSs always >= 0
     */
    public record InsertionResult(
        double insertedElementXSs, double shiftForSubsequentElementsSs, MeasuredLine measuredLine) {}

    private InsertionSpacingCalculator() {}

    /**
     * On a line with room to spare, the inserted element lands at the X that the committed layout
     * gives it, for as long as the elements in front of it stay where they are.
     *
     * @param edit   inserts one element, at or before the line's effective end, and removes none
     * @param layout the line's layout as it stands
     */
    public static InsertionResult calculateInsertion(ProjectedEdit edit, LayoutResult layout) {

        // The projection measures a tie by the pitches of its notes, and a note not yet on a line
        // can have none.
        try (var _ = new ProvisionalStamps(edit.walk())) {
            var line = edit.line();
            var insertIndex = edit.index();
            var projectedLine = edit.projectedLine();
            var measuredLine = MeasuredLine.from(edit, layout.lyricMeasurement());

            // Layout pins the terminal barline flush right, so the insertion does not shift it.
            var columns = measuredLine.columns().subList(0, projectedLine.effectiveElementCount());
            var springs = HorizontalSpacingCalculator.buildIdealSprings(
                columns, line, LineKeys.from(projectedLine));

            // Measured from where spacing put the left neighbor, not from where it is drawn: the
            // committed layout adds a stored offset to its own element only.
            double insertedElementXSs;
            var barBeforeCautionaryXSs = insertIndex == columns.size() - 1
                ? barBeforeCautionaryXSs(measuredLine)
                : null;

            if (barBeforeCautionaryXSs != null) {
                insertedElementXSs = barBeforeCautionaryXSs;
            } else if (insertIndex == 0) {
                insertedElementXSs = HorizontalSpacingCalculator.calculateAnchorXSs(columns, line);
            } else {
                var previousIndex = insertIndex - 1;
                // The live element, because the projection can hold a copy of it that is in no layout.
                insertedElementXSs = layout.spacedXSs(line.getElement(previousIndex))
                    + springs.get(previousIndex).naturalLengthSs();
            }

            var shiftSs = 0.0;
            var nextIndex = insertIndex + 1;

            if (nextIndex < columns.size()) {
                var requiredNextXSs = insertedElementXSs + springs.get(insertIndex).naturalLengthSs();
                // Never negative: a gap that is already wide enough stays as it is.
                shiftSs = Math.max(0, requiredNextXSs - layout.spacedXSs(line.getElement(insertIndex)));
            }

            return new InsertionResult(insertedElementXSs, shiftSs, measuredLine);
        }
    }

    /**
     * @param measuredLine holds at least one column
     * @return {@code null} when the line does not end in a bar that a cautionary stands behind, or
     *         does not fit
     */
    private static @Nullable Double barBeforeCautionaryXSs(MeasuredLine measuredLine) {
        var song = measuredLine.line().getSong();
        var bar = measuredLine.columns().getLast();
        var cautionary = CautionaryKeySignature.from(measuredLine.keys(), bar.getElement(), song.getLineRest());

        return cautionary instanceof CautionaryKeySignature.BehindBarLine behindBarLine && measuredLine.fits()
            ? behindBarLine.barXSs(bar, song.getLineWidthSs().value())
            : null;
    }

    public static boolean hasRoomForGraceNote(Line line, int atIndex, LayoutResult layout) {

        var edit = ProjectedEdit.inserting(line, atIndex, List.of(ElementType.GRACE_QUAVER.newInstance()));

        return calculateInsertion(edit, layout)
            .measuredLine()
            .fits();
    }

    /**
     * The whole batch is projected in one solve, so the verdict accounts for the slides' cumulative
     * demand; asking about each candidate separately would accept N slides that each fit alone but
     * jointly overrun the line.
     */
    public static boolean hasRoomForSlides(
        Line line, int[] sourceIndices, Slide slide, LyricMeasurement lyricMeasurement) {

        var effectiveCount = line.effectiveElementCount();
        var sourcesWithSlide = new TreeMap<Integer, StaffElement>();

        for (var sourceIndex : sourceIndices) {
            if (sourceIndex < 0 || sourceIndex >= effectiveCount) {
                return false;
            }

            var sourceElement = line.noteAt(sourceIndex);

            // Slide already present — it claims no further space, so the live element measures it.
            if (sourceElement.getSlide() != slide) {
                sourcesWithSlide.put(sourceIndex, new ElementWrite.SetSlide(slide).applied(sourceElement));
            }
        }

        // Nothing claims space — the projection is the line as it already stands, which already fits.
        if (sourcesWithSlide.isEmpty()) {
            return true;
        }

        return MeasuredLine
            .from(ProjectedEdit.substituting(line, sourcesWithSlide), lyricMeasurement)
            .fits();
    }
}
