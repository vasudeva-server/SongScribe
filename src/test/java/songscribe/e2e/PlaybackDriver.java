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
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.ui.component.MainFrameAccess;
import songscribe.ui.playback.PlaybackActions;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.ScalePlayer;

import static org.assertj.core.api.Assertions.fail;

/**
 * Stops playback, waits until it starts or stops, and reads what the application reports of the song
 * and the scale that play.
 */
final class PlaybackDriver {

    private static final int PLAYBACK_TIMEOUT_MS = 10_000;

    private static final long PLAYBACK_POLL_MILLIS = 10;

    static PlaybackActions actions() {
        return MainFrameAccess.playbackActions(AppDriver.mainFrame());
    }

    private static PlaybackController controller() {
        return ScoreDriver.scoreView().playback();
    }

    /**
     * Waits until the line of the note shows it as the one playing, and answers what {@code reading}
     * reads on the event thread at that moment.
     */
    <T> T readWhilePlaying(ScoreDriver score, ElementLocation noteLocation, String note, Supplier<T> reading) {
        return poll(
            () -> isPlayingOnItsLine(score, noteLocation) ? reading.get() : null,
            "playback never reached " + note);
    }

    /** Waits until the line shows a note as the one playing, and answers the index of that note. */
    int firstPlayingNoteIndex(ScoreDriver score, int lineIndex) {
        return poll(
            () -> {
                var playing = score.lineComponentOf(lineIndex).getPlayingNote();
                return playing == null ? null : playing.noteIndex();
            },
            "playback never showed a note of line " + lineIndex);
    }

    /**
     * Reads on the event thread until {@code reading} answers a value. It polls much more often than
     * AssertJ's {@code Pause}, so that it sees the note that is playing before the next one starts.
     */
    private static <T> T poll(Supplier<@Nullable T> reading, String failure) {
        var deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PLAYBACK_TIMEOUT_MS);

        while (System.nanoTime() < deadline) {
            var result = GuiActionRunner.execute(reading::get);

            if (result != null) {
                return result;
            }

            try {
                Thread.sleep(PLAYBACK_POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail("interrupted while waiting for playback");
            }
        }

        return fail(failure);
    }

    /** It reads a live line component, so call it on the event thread. */
    private static boolean isPlayingOnItsLine(ScoreDriver score, ElementLocation noteLocation) {
        var playing = score.lineComponentOf(noteLocation.lineIndex()).getPlayingNote();

        return playing != null
            && playing.noteIndex() == noteLocation.elementIndex()
            && playing.line() == score.song().getLine(noteLocation.lineIndex());
    }

    void stopPlayback() {
        GuiActionRunner.execute(controller()::stop);
    }

    /** Without the loop, the score of a short fixture can end before the test acts on it. */
    void loopPlayback() {
        GuiActionRunner.execute(() -> PlaybackDriver.actions().loopPlayback().setSelected(true));
    }

    boolean isPlaying() {
        return AppDriver.readOnEventThread(controller()::isPlaying);
    }

    void awaitPlaybackStart() {
        await("playback starts", this::isPlaying);
    }

    void awaitPlaybackStop() {
        await("playback stops", () -> !isPlaying());
    }

    /**
     * The event that makes the application stop the sound can arrive after the step of the test that
     * causes it.
     */
    void awaitSongAndScaleStop() {
        await("the song and the scale stop", () -> !isSongOrScalePlaying());
    }

    boolean isSongOrScalePlaying() {
        return AppDriver.readOnEventThread(() -> controller().isPlaying() || ScalePlayer.playing().get());
    }

    private static void await(String description, BooleanSupplier isMet) {
        Pause.pause(new Condition(description) {
            @Override
            public boolean test() {
                return isMet.getAsBoolean();
            }
        }, Timeout.timeout(PLAYBACK_TIMEOUT_MS));
    }
}
