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

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;

import songscribe.midi.MidiMetaMessageTypes;
import songscribe.midi.PlayingNoteMarker;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;

/**
 * Stops playback, waits until it starts or stops, and reads what the sequencer plays.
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
        await("playback starts", this::isPlaying);
    }

    void awaitPlaybackStop() {
        await("playback stops", () -> !isPlaying());
    }

    /** The sequencer stops some time after it is told to. */
    void awaitSequencerStop() {
        await("the sequencer stops", () -> !isSequencerRunning());
    }

    boolean isSequencerRunning() {
        return sequencer().isRunning();
    }

    /**
     * The sequence that the sequencer plays, or played last.
     *
     * @return {@code null} when nothing has played yet
     */
    @Nullable Sequence sequence() {
        return sequencer().getSequence();
    }

    PlayingNoteMarker firstMarker() {
        return metaMessages()
            .map(PlayingNoteMarker::from)
            .filter(Objects::nonNull)
            .findFirst()
            .orElseThrow();
    }

    /** The bytes of the first tempo event, which hold the length of one quarter note. */
    byte[] firstTempo() {
        return metaMessages()
            .filter(message -> message.getType() == MidiMetaMessageTypes.SET_TEMPO)
            .findFirst()
            .orElseThrow()
            .getData();
    }

    int programNumber() {
        return messages().stream()
            .filter(ShortMessage.class::isInstance)
            .map(ShortMessage.class::cast)
            .filter(message -> message.getCommand() == ShortMessage.PROGRAM_CHANGE)
            .findFirst()
            .orElseThrow()
            .getData1();
    }

    private Stream<MetaMessage> metaMessages() {
        return messages().stream().filter(MetaMessage.class::isInstance).map(MetaMessage.class::cast);
    }

    private List<MidiMessage> messages() {
        var track = Objects.requireNonNull(sequence()).getTracks()[0];

        return IntStream.range(0, track.size()).mapToObj(index -> track.get(index).getMessage()).toList();
    }

    private static Sequencer sequencer() {
        return Objects.requireNonNull(MidiController.sequencer);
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
