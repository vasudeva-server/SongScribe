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

import java.util.Map;

import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.ProjectedLine;

/**
 * Answers "will this lyric still fit?" for the in-place lyric editor, so a widening edit can be
 * refused <em>before</em> it is written to the model. An already-overflowing line is deliberately
 * not blocked, so the user can still shorten a syllable to recover. It runs the same horizontal
 * solve as the committed layout, so a line it accepts is one the layout can always place.
 */
public final class LyricEditFitCalculator {

    private LyricEditFitCalculator() {
    }

    /**
     * An empty line always fits.
     */
    public static boolean lineFits(Line line, LyricMeasurement lyricMeasurement) {
        return MeasuredLine
            .from(ProjectedLine.asItStands(line), line.nextLineRunningKey(), lyricMeasurement)
            .fits();
    }

    /**
     * A lyric that an edit would write on the element at {@code index}, for the script that is
     * measured.
     */
    public record Candidate(int index, Lyric lyric) {}

    /**
     * The end of a syllable candidate need only carry the correct continues-status
     * ({@link songscribe.dom.SyllableEnd#continuesWord}).
     */
    public static boolean lyricEditFits(Line line, Candidate candidate, LyricMeasurement lyricMeasurement) {
        var index = candidate.index();
        var put = new ElementWrite.PutLyric(lyricMeasurement.script(), candidate.lyric());

        return InsertionSpacingCalculator.fitsInPlace(
            line, Map.of(index, put.applied(line.getElement(index))), lyricMeasurement);
    }
}
