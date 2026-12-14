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

import songscribe.dom.KeyEdit;
import songscribe.dom.ProjectedLine;

/**
 * Answers "will this key change still fit?" for the key-editing UI, so an edit that cannot be
 * drawn is refused <em>before</em> it is written to the model.
 * <p>
 * The answer is for the whole edit: every line it reaches. Each line is measured by the same solve
 * the committed layout runs, so an edit this accepts is one the layout can always place.
 *
 * <p><b>Deliberate divergence from {@link LyricEditFitCalculator}, decided by the domain owner.</b>
 * That class's callers first ask {@link LyricEditFitCalculator#lineFits} and let the edit through
 * when the line was <em>already</em> overflowing, so a user can still shorten a syllable to
 * recover. Key edits get no such escape, and this class deliberately exposes no query that would
 * grant one; do not "fix" it.
 *
 * <p>Rejection covers these interactive edits only; a line that overflows on load or from any
 * non-key edit is still rendered overflowing, since refusing would make a document unopenable.
 *
 * <p>Pure measurement: the song holds on return what it held on entry, and nothing is recorded. EDT-only,
 * because the edit's accidentals are on the live notes while the lines are measured.
 */
public final class KeyEditFitCalculator {

    private KeyEditFitCalculator() {
    }

    /**
     * @return whether every line that {@code edit} changes fits its song's line width
     */
    public static boolean fits(KeyEdit edit, LyricMeasurement lyricMeasurement) {
        var lines = edit.lines();
        var gateEdit = new AccidentalFitGate.Edit(
            lines.stream().map(ProjectedLine::line).toList(), edit.walk(), List.of());
        var verdict = AccidentalFitGate.judge(gateEdit, lyricMeasurement, () -> linesFit(lines, lyricMeasurement));

        return verdict == AccidentalFitGate.Verdict.FITS;
    }

    private static boolean linesFit(List<ProjectedLine> lines, LyricMeasurement lyricMeasurement) {
        var lastIndex = lines.size() - 1;
        var staffRightMarginSs = lines.getLast().line().getSong().getLineWidthSs().value();

        for (var i = 0; i <= lastIndex; i++) {
            var projectedLine = lines.get(i);
            var nextLineStartKey = i < lastIndex
                ? lines.get(i + 1).startKey()
                : projectedLine.line().nextLineRunningKey();

            if (!MeasuredLine.of(projectedLine, nextLineStartKey, lyricMeasurement).fitsWithinLine(staffRightMarginSs)) {
                return false;
            }
        }

        return true;
    }
}
