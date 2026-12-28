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

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.sound.midi.Sequence;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.midi.MidiSequences;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.SequencerReader;

import static org.assertj.core.api.Assertions.fail;

/**
 * Stops playback, waits until it starts or stops, and reads what the sequencer plays.
 */
final class PlaybackDriver {

    private static final int PLAYBACK_TIMEOUT_MS = 10_000;

    private static final long PLAYBACK_POLL_MILLIS = 10;

    /**
     * Waits until the line of the note shows it as the one playing, and answers what {@code reading}
     * reads on the event thread at that moment.
     */
    <T> T readWhilePlaying(ScoreDriver score, ElementLocation noteLocation, String note, Supplier<T> reading) {
        var deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PLAYBACK_TIMEOUT_MS);

        while (System.nanoTime() < deadline) {
            var result = GuiActionRunner.execute(
                () -> isPlayingOnItsLine(score, noteLocation) ? reading.get() : null);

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

        return fail("playback never reached " + note);
    }

    /** It reads a live line component, so call it on the event thread. */
    private static boolean isPlayingOnItsLine(ScoreDriver score, ElementLocation noteLocation) {
        var playing = score.lineComponentOf(noteLocation.lineIndex()).getPlaying();

        return playing != null
            && playing.noteIndex() == noteLocation.elementIndex()
            && playing.line() == score.song().getLine(noteLocation.lineIndex());
    }

    void stopPlayback() {
        GuiActionRunner.execute(PlaybackController::stop);
    }

    /** Without the loop, the score of a short fixture can end before the test acts on it. */
    void loopPlayback() {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.LOOP_PLAYBACK, true));
    }

    boolean isPlaying() {
        return AppDriver.readOnEventThread(PlaybackController::isPlaying);
    }

    void awaitPlaybackStart() {
        await("playback starts", this::isPlaying);
    }

    void awaitPlaybackStop() {
        await("playback stops", () -> !isPlaying());
    }

    /**
     * The event that makes the application stop the sequencer can arrive after the step of the test
     * that causes it.
     */
    void awaitSequencerStop() {
        await("the sequencer stops", () -> !isSequencerRunning());
    }

    boolean isSequencerRunning() {
        return SequencerReader.isRunning();
    }

    /**
     * The sequence that the sequencer plays, or played last.
     *
     * @return {@code null} when nothing has played yet
     */
    @Nullable Sequence sequence() {
        return SequencerReader.sequence();
    }

    ElementLocation firstReachedElement() {
        return MidiSequences.marks(playedSequence()).getFirst().location();
    }

    /** The microseconds that one quarter note lasts at the first tempo of the sequence. */
    int firstTempo() {
        return MidiSequences.firstTempo(playedSequence());
    }

    int programNumber() {
        return MidiSequences.programNumber(playedSequence());
    }

    private Sequence playedSequence() {
        return Objects.requireNonNull(sequence());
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
