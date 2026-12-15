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

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.ui.playback.PlaybackController;

/**
 * Stops playback, and waits until it starts or stops.
 */
final class PlaybackDriver {

    private static final int PLAYBACK_TIMEOUT_MS = 10_000;

    void stopPlayback() {
        GuiActionRunner.execute(PlaybackController::stop);
    }

    boolean isPlaying() {
        return AppDriver.readOnEventThread(PlaybackController::isPlaying);
    }

    void awaitPlaybackStart() {
        awaitPlaying(true);
    }

    void awaitPlaybackStop() {
        awaitPlaying(false);
    }

    private void awaitPlaying(boolean playing) {
        Pause.pause(new Condition(playing ? "playback starts" : "playback stops") {
            @Override
            public boolean test() {
                return isPlaying() == playing;
            }
        }, Timeout.timeout(PLAYBACK_TIMEOUT_MS));
    }
}
