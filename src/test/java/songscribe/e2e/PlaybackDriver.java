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

package songscribe.e2e;

import java.util.concurrent.TimeUnit;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives playback: opens MIDI, and starts, stops and waits for playback.
 */
final class PlaybackDriver {

    /** How long opening the synthesizer and the sequencer may take. */
    private static final long MIDI_OPEN_TIMEOUT_SECONDS = 30;

    private static final int PLAYBACK_TIMEOUT_MS = 10_000;

    private final AppDriver app;

    PlaybackDriver(AppDriver app) {
        this.app = app;
    }

    /**
     * The e2e boot builds the main window without the application's {@code main}, which is what
     * opens MIDI, so without this nothing plays and the synthesizer has no instruments.
     */
    void openMidi() throws InterruptedException {
        if (!MidiController.isAvailable()) {
            assertThat(MidiController.openMidiAsync().await(MIDI_OPEN_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                .as("MIDI initialization ends")
                .isTrue();
        }

        assertThat(MidiController.isAvailable()).as("the sequencer is open").isTrue();
    }

    /** Clicks Stop when the song plays, and does nothing when it does not. */
    void stopPlayback() {
        if (isPlaying()) {
            app.clickAction(PlaybackController.PLAY_STOP_ACTION);
        }
    }

    static boolean isPlaying() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(PlaybackController::isPlaying));
    }

    /** Waits until playback has started or stopped, as {@code playing} says. */
    static void awaitPlaying(boolean playing) {
        Pause.pause(new Condition(playing ? "playback starts" : "playback stops") {
            @Override
            public boolean test() {
                return isPlaying() == playing;
            }
        }, Timeout.timeout(PLAYBACK_TIMEOUT_MS));
    }
}
