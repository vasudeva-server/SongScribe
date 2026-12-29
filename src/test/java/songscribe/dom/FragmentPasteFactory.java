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

package songscribe.dom;

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.StaffElementRun.ElementRange;

import static songscribe.NullGuards.assertNonNull;
import static org.assertj.core.api.Assertions.assertThat;

/** Prepares and lands the pastes of tests. */
final class FragmentPasteFactory {

    private FragmentPasteFactory() {
    }

    /** {@link Fragment#capture} of a range that leaves something to copy. */
    static Fragment captured(Line line, ElementRange range) {
        return assertNonNull(Fragment.capture(line, range));
    }

    /** A paste of {@code fragment} at {@code insertIndex} of {@code line} that asks no question. */
    static FragmentPaste readyPaste(Fragment fragment, Line line, int insertIndex) {
        return readyPaste(fragment, line, new StaffElementRun.InsertionTarget.AtIndex(insertIndex));
    }

    /** A paste of {@code fragment} at {@code target} of {@code line} that asks no question. */
    static FragmentPaste readyPaste(Fragment fragment, Line line, StaffElementRun.InsertionTarget target) {
        var outcome = fragment.preparePasteAt(line, target);

        assertThat(outcome).isInstanceOf(FragmentPaste.Outcome.Ready.class);

        return ((FragmentPaste.Outcome.Ready) outcome).paste();
    }

    /** Lands {@code paste} inside a modification bracket of {@code line}'s song, and returns what it reported. */
    static List<ReportedChange> land(FragmentPaste paste, Line line) {
        var entries = new ArrayList<ReportedChange>();

        BatchReplay.ReportRecorder.whileRecording(line.getSong(), recorder -> {
            line.getSong().withModification(paste::land);
            recorder.reports().forEach(entries::addAll);
        });

        return entries;
    }
}
