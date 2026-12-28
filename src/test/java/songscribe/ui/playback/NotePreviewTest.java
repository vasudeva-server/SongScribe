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

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.midi.MidiProgram;
import songscribe.ui.playback.RecordingReceiver.NoteAct;
import songscribe.ui.playback.RecordingReceiver.NoteEvent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One preview sounds at a time, and each one ends once. Each test does all its steps in one task of
 * the event thread, so that the timer of a preview cannot run between them.
 */
class NotePreviewTest extends UnitTest {

    private static final MidiProgram PROGRAM = new MidiProgram(0);
    private static final int FIRST_PITCH = 60;
    private static final int SECOND_PITCH = 64;

    @Test
    void testASecondPreviewEndsTheFirstBeforeItSounds() {
        var receiver = new RecordingReceiver();
        var preview = new NotePreview(new MidiOutput(receiver));

        var events = GuiActionRunner.execute(() -> {
            preview.play(FIRST_PITCH, PROGRAM);
            preview.play(SECOND_PITCH, PROGRAM);
            var sent = receiver.noteEvents();
            preview.stop();

            return sent;
        });

        assertThat(events).containsExactly(
            new NoteEvent(NoteAct.ON, FIRST_PITCH),
            new NoteEvent(NoteAct.OFF, FIRST_PITCH),
            new NoteEvent(NoteAct.ON, SECOND_PITCH));
    }

    @Test
    void testAPreviewEndsOnceWhenItIsStoppedTwice() {
        var receiver = new RecordingReceiver();
        var preview = new NotePreview(new MidiOutput(receiver));

        GuiActionRunner.execute(() -> {
            preview.play(FIRST_PITCH, PROGRAM);
            preview.stop();
            preview.stop();
        });

        assertThat(receiver.noteEvents()).containsExactly(
            new NoteEvent(NoteAct.ON, FIRST_PITCH),
            new NoteEvent(NoteAct.OFF, FIRST_PITCH));
    }
}
