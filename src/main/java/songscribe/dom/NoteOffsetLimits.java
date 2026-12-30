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

import java.util.List;

/**
 * Where layout holds a note whose horizontal offset would carry it too close to a neighbor of its beam
 * or of its melisma, leave its tie or its glissando no room, or leave a melisma line no room. Layout computes
 * it, and {@code dom} imports nothing from layout, so a load is given it.
 */
@FunctionalInterface
public interface NoteOffsetLimits {

    /** What stops a note from standing where its offset would carry it. */
    enum Cause {
        BEAM,
        TIE,
        MELISMA,
        GLISSANDO
    }

    /**
     * A note that a beam, a tie, a melisma or a glissando holds back, and the horizontal offset that puts
     * it where layout draws it.
     */
    record LimitedOffset(ElementInLine note, Ss offset, Cause cause) {
    }

    /**
     * An offset that a save wrote at the limit is not limited again, although the file rounds it. A
     * song would otherwise open modified every time.
     *
     * @param song its keys, accidentals and lyrics are settled
     * @return in song order, each note whose offset layout limits, as the view lays the song out when
     *     it opens; empty when it limits none
     */
    List<LimitedOffset> limitedOffsets(Song song);
}
