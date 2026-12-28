/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.playback;

import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;

/**
 * Records the notes that start and end on the receiver that note previews use, and passes every
 * message on to it. Create and close it on the event thread. MIDI must be open.
 */
public final class PreviewRecorder implements Receiver {

    /** One start or end of a note. */
    public record Sent(Kind kind, int pitch) {}

    public enum Kind {
        NOTE_ON,
        NOTE_OFF
    }

    private final Receiver target;
    private final List<Sent> sent = new ArrayList<>();

    private PreviewRecorder(Receiver target) {
        this.target = target;
    }

    /** Ends a preview that sounds, so the record starts in silence. */
    public static PreviewRecorder install() {
        NotePreview.stop();
        var target = MidiController.midiReceiver;

        if (target == null) {
            throw new IllegalStateException("MIDI is not open");
        }

        var recorder = new PreviewRecorder(target);
        MidiController.midiReceiver = recorder;
        return recorder;
    }

    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    @Override
    public void send(MidiMessage message, long timeStamp) {
        if (message instanceof ShortMessage shortMessage) {
            var command = shortMessage.getCommand();

            if (command == ShortMessage.NOTE_ON) {
                sent.add(new Sent(Kind.NOTE_ON, shortMessage.getData1()));
            } else if (command == ShortMessage.NOTE_OFF) {
                sent.add(new Sent(Kind.NOTE_OFF, shortMessage.getData1()));
            }
        }

        target.send(message, timeStamp);
    }

    /** Puts the receiver back, and leaves it open. */
    @Override
    public void close() {
        MidiController.midiReceiver = target;
    }
}
