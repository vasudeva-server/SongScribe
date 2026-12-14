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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProjectedLine;
import songscribe.dom.Slide;
import songscribe.dom.StaffElement;

/**
 * Spacing calculations for an edit of a line's elements, answering where an inserted element goes
 * and whether the line still fits, without committing to a full relayout.
 * <p>
 * Pure measurement: neither the line nor the elements of the edit are mutated. The verdict is that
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
     * @param edit   inserts one element, at or before the line's effective end, and removes none
     * @param layout the line's layout as it stands
     */
    public static InsertionResult calculateInsertion(
        ProjectedEdit edit, LayoutResult layout, LyricMeasurement lyricMeasurement) {

        var line = edit.line();
        var insertIndex = edit.index();
        var projectedLine = edit.projectedLine();
        var measuredLine = MeasuredLine.of(edit, lyricMeasurement);

        // Layout pins the terminal barline flush right, so the insertion does not shift it.
        var columns = measuredLine.columns().subList(0, projectedLine.effectiveElementCount());
        var springs = LyricLift.applyLyricLift(HorizontalSpacingCalculator.buildSprings(columns, line), columns);

        // The element lands where its left neighbor's spring wants it, measured from that
        // neighbor's *current* position — only what follows the insertion point moves.
        double insertedElementXSs;

        if (insertIndex == 0) {
            insertedElementXSs = HorizontalSpacingCalculator.calculateAnchorXSs(columns.getFirst(), line);
        } else {
            var previousIndex = insertIndex - 1;
            insertedElementXSs = layout.getElementXSs(projectedLine.getElement(previousIndex))
                + springs.get(previousIndex).naturalLengthSs();
        }

        var shiftSs = 0.0;
        var nextIndex = insertIndex + 1;

        if (nextIndex < columns.size()) {
            var requiredNextXSs = insertedElementXSs + springs.get(insertIndex).naturalLengthSs();
            // Never negative: a gap that is already wide enough stays as it is.
            shiftSs = Math.max(0, requiredNextXSs - layout.getElementXSs(projectedLine.getElement(nextIndex)));
        }

        return new InsertionResult(insertedElementXSs, shiftSs, measuredLine);
    }

    /**
     * The line is measured in the keys the paste leaves it in, and without the key changes that the
     * paste removes because the fragment's key makes them restate the key in effect.
     */
    public static MeasuredLine calculateFragmentInsertion(ProjectedEdit edit, LyricMeasurement lyricMeasurement) {
        return MeasuredLine.of(
            edit.projectedLine().withoutRestatedKeyChanges(), edit.nextLineStartKey(), lyricMeasurement);
    }

    public static boolean hasRoomForGraceNote(
        Line line, int atIndex, LayoutResult layout, LyricMeasurement lyricMeasurement) {

        var edit = ProjectedEdit.inserting(line, atIndex, List.of(ElementType.GRACE_QUAVER.newInstance()));

        return calculateInsertion(edit, layout, lyricMeasurement)
            .measuredLine()
            .fitsWithinLine(line.getSong().getLineWidthSs().value());
    }

    /**
     * The whole batch is projected in one solve, so the verdict accounts for the slides' cumulative
     * demand; asking about each candidate separately would accept N slides that each fit alone but
     * jointly overrun the line.
     */
    public static boolean hasRoomForSlides(
        Line line, int[] sourceIndices, Slide slide, LyricMeasurement lyricMeasurement) {

        var effectiveCount = line.effectiveElementCount();
        var sourcesWithSlide = new HashMap<Integer, StaffElement>();

        for (var sourceIndex : sourceIndices) {
            if (sourceIndex < 0 || sourceIndex >= effectiveCount) {
                return false;
            }

            var sourceElement = line.noteAt(sourceIndex);

            // Slide already present — it claims no further space, so the live element measures it.
            if (sourceElement.getSlide() != slide) {
                var sourceWithSlide = sourceElement.clone();
                sourceWithSlide.setSlide(slide);
                sourcesWithSlide.put(sourceIndex, sourceWithSlide);
            }
        }

        // Nothing claims space — the projection is the line as it already stands, which already fits.
        if (sourcesWithSlide.isEmpty()) {
            return true;
        }

        return fitsInPlace(line, sourcesWithSlide, lyricMeasurement);
    }

    /**
     * Whether {@code line} fits its song's line width with each element of {@code standIns} in the
     * place of the element at its index. A stand-in for the terminal barline is not measured,
     * because layout pins the terminal flush right, and a line that holds only its terminal always
     * fits.
     */
    public static boolean fitsInPlace(
        Line line, Map<Integer, ? extends StaffElement> standIns, LyricMeasurement lyricMeasurement) {

        var effectiveCount = line.effectiveElementCount();

        if (effectiveCount == 0) {
            return true;
        }

        var projectedLine = ProjectedLine.asItStands(line);

        for (var standIn : standIns.entrySet()) {
            var index = standIn.getKey();

            if (index < effectiveCount) {
                projectedLine = projectedLine.withStandIn(index, standIn.getValue());
            }
        }

        return MeasuredLine
            .of(projectedLine, line.nextLineRunningKey(), lyricMeasurement)
            .fitsWithinLine(line.getSong().getLineWidthSs().value());
    }
}
