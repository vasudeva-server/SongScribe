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

import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;

/** Keeps the notes that it is sent, in place of a synthesizer that sounds them. */
final class RecordingReceiver implements Receiver {

    /** What a message does to a note. */
    enum NoteAct {
        ON,
        OFF
    }

    /** A note-on or a note-off. */
    record NoteEvent(NoteAct act, int pitch) {
    }

    private final List<NoteEvent> noteEvents = new ArrayList<>();

    /** In the order in which they arrived. */
    List<NoteEvent> noteEvents() {
        return List.copyOf(noteEvents);
    }

    @Override
    public void send(MidiMessage message, long timeStamp) {
        if (!(message instanceof ShortMessage shortMessage)) {
            return;
        }

        if (shortMessage.getCommand() == ShortMessage.NOTE_ON) {
            noteEvents.add(new NoteEvent(NoteAct.ON, shortMessage.getData1()));
        } else if (shortMessage.getCommand() == ShortMessage.NOTE_OFF) {
            noteEvents.add(new NoteEvent(NoteAct.OFF, shortMessage.getData1()));
        }
    }

    @Override
    public void close() {
    }
}
