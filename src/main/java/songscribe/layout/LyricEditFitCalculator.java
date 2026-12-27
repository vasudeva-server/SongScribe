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

import songscribe.dom.Line;
import songscribe.dom.LyricChain;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricPosition;
import songscribe.dom.ProjectedLine;
import songscribe.dom.ProjectedSong;

/**
 * Answers "will this lyric still fit?" for the in-place lyric editor, so a widening edit can be
 * refused <em>before</em> it is written to the model. It runs the same horizontal solve as the
 * committed layout, so a line it finds room on is one the layout can always place.
 */
public final class LyricEditFitCalculator {

    private LyricEditFitCalculator() {
    }

    /**
     * An empty line always fits.
     */
    public static boolean lineFits(Line line, LyricMeasurement lyricMeasurement) {
        return MeasuredLine
            .from(ProjectedSong.asItStands(line.getSong()).projectedLine(line), lyricMeasurement)
            .fits();
    }

    /**
     * Judges the edit on every line where it changes a lyric, or changes whether a syllable is
     * missing. A line that overflows before the edit never refuses it, so that the user can still
     * shorten a syllable to recover.
     *
     * @param position the element that the edit is made on
     * @param edit     in the script that is measured; one that {@link LyricChain#commit} refuses
     *                 changes nothing, so it fits
     * @return {@link EditFitGate.Verdict.EditedLineFull} with the line of {@code position} when that
     *     line fits before the edit and not after it; otherwise
     *     {@link EditFitGate.Verdict.OtherLineFull} when that is true of another line; otherwise
     *     {@link EditFitGate.Verdict.Fits}
     */
    public static EditFitGate.Verdict judge(
        LyricPosition<Line> position, LyricEdit edit, LyricMeasurement lyricMeasurement) {

        var script = lyricMeasurement.script();
        var filledLines = ProjectedSong.afterLyricEdit(position, script, edit)
            .linesWithChangedLyrics(script).stream()
            .filter(projectedLine -> !MeasuredLine.from(projectedLine, lyricMeasurement).fits())
            .map(ProjectedLine::line)
            .filter(line -> lineFits(line, lyricMeasurement))
            .toList();

        if (filledLines.isEmpty()) {
            return new EditFitGate.Verdict.Fits();
        }

        return filledLines.contains(position.run())
            ? new EditFitGate.Verdict.EditedLineFull(position.run())
            : new EditFitGate.Verdict.OtherLineFull();
    }
}
