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

package songscribe.midi;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementLocation;
import songscribe.midi.MidiSequences.Mark;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.B_POSITION;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.oneLineSong;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.marks;
import static songscribe.midi.MidiSequences.playbackOf;

/**
 * The {@link ReachedElementMarker}s that {@link MidiSequenceBuilder} puts in a sequence: one for
 * each step of the {@link songscribe.dom.PlayOrder}, at the tick where playback reaches it.
 */
class MidiMarkerTest extends UnitTest {

    /** The elements of {@code |: A :| B}. */
    private static final int OPENER_INDEX = 0;
    private static final int A_INDEX = 1;
    private static final int CLOSER_INDEX = 2;
    private static final int B_INDEX = 3;

    @Test
    void testTheSequenceMarksEachStepAtTheTickWherePlaybackReachesIt() throws Exception {
        var song = oneLineSong(line -> {
            line.append(repeatLeft());
            line.append(note(A_POSITION));
            line.append(repeatRight());
            line.append(note(B_POSITION));
        });
        var quarter = BeatUnit.CROTCHET.ticks();

        var sequence = playbackOf(song, REPEATED_PLAYBACK);

        assertThat(marks(sequence)).containsExactly(
            markAt(0, OPENER_INDEX),
            markAt(0, A_INDEX),
            markAt(quarter, A_INDEX),
            markAt(2L * quarter, CLOSER_INDEX),
            markAt(2L * quarter, B_INDEX));
    }

    private static Mark markAt(long tick, int elementIndex) {
        return new Mark(tick, new ElementLocation(FIRST_LINE, elementIndex));
    }
}
