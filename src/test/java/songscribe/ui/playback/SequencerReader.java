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

package songscribe.ui.playback;

import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;

import org.jspecify.annotations.Nullable;

/**
 * Lets a test in another package read the sequencer, which production code shows only to this package.
 * MIDI must be open.
 */
public final class SequencerReader {

    private SequencerReader() {
    }

    public static boolean isRunning() {
        return sequencer().isRunning();
    }

    /**
     * @return the sequence that plays, or that played last, and {@code null} when nothing has played yet
     */
    public static @Nullable Sequence sequence() {
        return sequencer().getSequence();
    }

    private static Sequencer sequencer() {
        var devices = MidiController.devices();

        if (devices == null) {
            throw new IllegalStateException("MIDI is not open");
        }

        return devices.sequencer();
    }
}
