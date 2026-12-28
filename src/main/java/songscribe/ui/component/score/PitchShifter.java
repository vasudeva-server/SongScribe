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

package songscribe.ui.component.score;

import songscribe.dom.Line;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.ui.playback.NoteFeedback;

/**
 * Shifts the pitch of a range of notes as one edit.
 * <p>
 * A moved note takes the accidental in force at its new staff position. A shift is never refused and
 * never asks the user anything.
 */
public final class PitchShifter {

    private PitchShifter() {
    }

    /**
     * Every note tied to a note in the range moves too, across lines. One undo restores them all.
     */
    public static void shiftPitch(Line line, ElementRange range, int deltaSp) {
        var notes = line.notesIn(range);

        if (notes.isEmpty()) {
            return;
        }

        var shift = ProvisionalPitchShift.of(notes);
        var clampedDeltaSp = shift.clamp(deltaSp);

        if (clampedDeltaSp == 0) {
            return;
        }

        shift.moveBy(clampedDeltaSp);
        shift.commit();

        // Played only now, after the song's chain walk run by commit has decided what the moved
        // note sounds.
        NoteFeedback.SELECTED.play(notes.getFirst());
    }
}
