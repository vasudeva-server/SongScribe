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
import java.util.concurrent.atomic.AtomicReference;

import songscribe.dom.KeyEdit;
import songscribe.dom.ProjectedLine;

/**
 * Answers "will this key change still fit?" for the key-editing UI, so an edit that cannot be
 * drawn is refused <em>before</em> it is written to the model.
 * <p>
 * The answer is for the whole edit: every line it changes. Each line is measured by the same solve
 * the committed layout runs, so an edit this accepts is one the layout can always place.
 *
 * <p><b>Deliberate divergence from {@link LyricEditFitCalculator}, decided by the domain owner.</b>
 * That class's callers first ask {@link LyricEditFitCalculator#lineFits} and let the edit through
 * when the line was <em>already</em> overflowing, so a user can still shorten a syllable to
 * recover. Key edits get no such escape for the lines they change, and this class deliberately
 * exposes no query that would grant one; do not "fix" it.
 *
 * <p>Rejection covers these interactive edits only; a line that overflows on load or from any
 * non-key edit is still rendered overflowing, since refusing would make a document unopenable.
 *
 * <p>Pure measurement: the song holds on return what it held on entry, and nothing is recorded. EDT-only,
 * because the edit's accidentals are on the live notes while the lines are measured.
 */
public final class KeyEditFitCalculator {

    /**
     * When several of {@link KeyEdit#lines()} have no room, the first one in song order decides
     * between {@link #EDITED_LINE_FULL} and {@link #OTHER_LINE_FULL}. {@link #ACCIDENTALS_FULL}
     * means that all of them have room.
     */
    public enum Verdict {

        /** Every line has room. */
        FITS,

        /** The line that the key is written on has no room. */
        EDITED_LINE_FULL,

        /**
         * Another line of {@link KeyEdit#lines()} has no room for the key signature or cautionary
         * that the edit gives it.
         */
        OTHER_LINE_FULL,

        /**
         * A line outside {@link KeyEdit#lines()} has no room for the accidentals that the edit adds
         * to it.
         */
        ACCIDENTALS_FULL
    }

    private KeyEditFitCalculator() {
    }

    public static Verdict judge(KeyEdit edit, LyricMeasurement lyricMeasurement) {
        var gateEdit = new AccidentalFitGate.Edit(
            edit.lines().stream().map(ProjectedLine::line).toList(), edit.walk(), List.of());
        var changedLinesVerdict = new AtomicReference<>(Verdict.FITS);

        // The changed lines are measured inside the gate, because the edit's accidentals are on the
        // notes only there.
        var gateVerdict = AccidentalFitGate.judge(gateEdit, lyricMeasurement, () -> {
            var verdict = judgeChangedLines(edit, lyricMeasurement);
            changedLinesVerdict.set(verdict);

            return verdict == Verdict.FITS;
        });

        return gateVerdict == AccidentalFitGate.Verdict.OTHER_LINE_FULL
            ? Verdict.ACCIDENTALS_FULL
            : changedLinesVerdict.get();
    }

    private static Verdict judgeChangedLines(KeyEdit edit, LyricMeasurement lyricMeasurement) {
        var lines = edit.lines();
        var lastIndex = lines.size() - 1;

        for (var i = 0; i <= lastIndex; i++) {
            var projectedLine = lines.get(i);
            var nextLineStartKey = i < lastIndex
                ? lines.get(i + 1).startKey()
                : projectedLine.line().nextLineRunningKey();

            if (!MeasuredLine.from(projectedLine, nextLineStartKey, lyricMeasurement).fits()) {
                return projectedLine.line() == edit.editedLine()
                    ? Verdict.EDITED_LINE_FULL
                    : Verdict.OTHER_LINE_FULL;
            }
        }

        return Verdict.FITS;
    }
}
