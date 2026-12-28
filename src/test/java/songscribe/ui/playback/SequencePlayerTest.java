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
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaEventListener;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.midi.MidiMetaMessageTypes;
import songscribe.midi.MidiProgram;
import songscribe.ui.playback.RecordingReceiver.NoteAct;
import songscribe.ui.playback.RecordingReceiver.NoteEvent;
import songscribe.ui.playback.SequencePlayer.Passes;
import songscribe.ui.playback.SequencePlayer.Run;
import songscribe.ui.playback.SequencePlayer.Use;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** One run at a time is current, and its use hears that it ended exactly once. */
class SequencePlayerTest extends UnitTest {

    private static final int TICKS_PER_QUARTER = 480;
    private static final long SEQUENCE_TICKS = 4_800;
    private static final int PREVIEW_PITCH = 60;
    private static final MidiProgram PREVIEW_PROGRAM = new MidiProgram(0);

    /** Any type that is not the end of the track. */
    private static final int MARKER_TYPE = 0x06;

    private final Sequence sequence = newSequence();

    /** Every listener that the player added, in order, the removed ones included. */
    private final List<MetaEventListener> addedListeners = new ArrayList<>();

    private Sequencer sequencer;
    private RecordingReceiver receiver;
    private NotePreview preview;
    private SequencePlayer player;

    @BeforeEach
    void createPlayer() {
        addedListeners.clear();
        sequencer = mock(Sequencer.class);
        when(sequencer.getTickLength()).thenReturn(SEQUENCE_TICKS);
        doAnswer(invocation -> addedListeners.add(invocation.getArgument(0)))
            .when(sequencer).addMetaEventListener(any());
        receiver = new RecordingReceiver();
        var output = new MidiOutput(receiver);
        preview = new NotePreview(output);
        player = new SequencePlayer(sequencer, output, preview);
    }

    @Test
    void testAStartEndsTheRunOfAnotherUse() {
        var earlier = new RecordingUse();
        var later = new RecordingUse();
        start(earlier);

        start(later);

        assertThat(earlier.endCount).as("ends of the displaced run").isEqualTo(1);
        assertThat(later.endCount).as("ends of the new run").isZero();
    }

    @Test
    void testAStartEndsTheRunOfTheSameUse() {
        var use = new RecordingUse();
        var displaced = start(use);

        var current = start(use);

        assertThat(use.endCount).as("ends after the second start").isEqualTo(1);

        stop(displaced);
        assertThat(use.endCount).as("ends after a stop of the displaced run").isEqualTo(1);

        stop(current);
        assertThat(use.endCount).as("ends after a stop of the current run").isEqualTo(2);
    }

    @Test
    void testAStartStopsThePreview() {
        var events = GuiActionRunner.execute(() -> {
            preview.play(PREVIEW_PITCH, PREVIEW_PROGRAM);
            player.start(new RecordingUse(), sequence, Passes.ONE);

            return receiver.noteEvents();
        });

        assertThat(events).containsExactly(
            new NoteEvent(NoteAct.ON, PREVIEW_PITCH),
            new NoteEvent(NoteAct.OFF, PREVIEW_PITCH));
    }

    @Test
    void testAStopStopsTheSequencer() {
        var run = start(new RecordingUse());
        clearInvocations(sequencer);

        stop(run);

        verify(sequencer).stop();
    }

    @Test
    void testAUseHearsOneEndWhenItsRunIsStoppedTwice() {
        var use = new RecordingUse();
        var run = start(use);

        stop(run);
        assertThat(use.endCount).as("ends after the first stop").isEqualTo(1);

        stop(run);
        assertThat(use.endCount).as("ends after the second stop").isEqualTo(1);
    }

    @Test
    void testAUseHearsOneEndWhenItsTrackEndsAndItsRunIsThenStopped() {
        var use = new RecordingUse();
        var run = start(use);

        send(addedListeners.getLast(), MidiMetaMessageTypes.END_OF_TRACK);
        assertThat(use.endCount).as("ends after the end of the track").isEqualTo(1);
        assertThat(use.messages).as("the end of the track as a message").isEmpty();

        stop(run);
        assertThat(use.endCount).as("ends after a stop").isEqualTo(1);
    }

    @ParameterizedTest(name = "position {0} in a sequence of {1} ticks plays on from {2}")
    @CsvSource({
        "960, 4800, 960",
        "960, 960, 960",
        "960, 480, 480"
    })
    void testAReplacementPlaysOnFromTheSamePositionOrFromTheEndOfAShorterSequence(
        long position, long newLength, long expectedPosition
    ) throws InvalidMidiDataException {
        var use = new RecordingUse();
        var run = start(use);
        clearInvocations(sequencer);
        when(sequencer.getTickPosition()).thenReturn(position);
        when(sequencer.getTickLength()).thenReturn(newLength);
        var replacement = newSequence();

        replace(run, replacement);

        var inOrder = inOrder(sequencer);
        inOrder.verify(sequencer).setSequence(replacement);
        inOrder.verify(sequencer).setTickPosition(expectedPosition);
        inOrder.verify(sequencer).start();
        assertThat(use.endCount).as("ends that the replacement reports").isZero();
    }

    @ParameterizedTest(name = "position {0}, repeat tick {1} then {2}: plays on from {3}")
    @CsvSource({
        "1500, 960, 480, 1020",
        "1500, 960, 1440, 1980",
        "960, 960, 480, 480",
        "700, 960, 480, 480",
        "200, 960, 480, 200"
    })
    void testAReplacementKeepsThePlaceRelativeToWhereTheRepeatsStart(
        long position, long oldRepeatTick, long newRepeatTick, long expectedPosition
    ) {
        var run = GuiActionRunner.execute(
            () -> player.start(new RecordingUse(), sequence, new Passes.Endless(oldRepeatTick)));
        assertThat(run).isNotNull();
        clearInvocations(sequencer);
        when(sequencer.getTickPosition()).thenReturn(position);

        GuiActionRunner.execute(
            () -> run.replaceSequence(newSequence(), new Passes.Endless(newRepeatTick)));

        verify(sequencer).setTickPosition(expectedPosition);
        verify(sequencer).setLoopStartPoint(newRepeatTick);
    }

    @Test
    void testAReplacementOnARunThatEndedThrows() {
        var run = start(new RecordingUse());
        stop(run);

        assertThatIllegalStateException().isThrownBy(
            () -> GuiActionRunner.execute(() -> run.replaceSequence(sequence, Passes.ONE)));
    }

    @Test
    void testAStartThatTheSequencerRefusesEndsTheEarlierRunAndReportsNothingToTheNewUse()
        throws InvalidMidiDataException {
        var earlier = new RecordingUse();
        var refused = new RecordingUse();
        var earlierRun = start(earlier);
        var refusedSequence = refusedSequence();

        GuiActionRunner.execute(() ->
            assertThatExceptionOfType(InvalidMidiDataException.class)
                .isThrownBy(() -> player.start(refused, refusedSequence, Passes.ONE)));

        assertThat(earlier.endCount).as("ends of the earlier run").isEqualTo(1);
        assertThat(refused.endCount).as("ends of the refused start").isZero();

        stop(earlierRun);
        assertThat(earlier.endCount).as("ends of the earlier run after a stop of it").isEqualTo(1);
    }

    @Test
    void testAReplacementThatTheSequencerRefusesLeavesTheRunCurrent() throws InvalidMidiDataException {
        var use = new RecordingUse();
        var run = start(use);
        var refusedSequence = refusedSequence();

        GuiActionRunner.execute(() ->
            assertThatExceptionOfType(InvalidMidiDataException.class)
                .isThrownBy(() -> run.replaceSequence(refusedSequence, Passes.ONE)));
        assertThat(use.endCount).as("ends after the refusal").isZero();

        stop(run);
        assertThat(use.endCount).as("ends after the stop").isEqualTo(1);
    }

    @Test
    void testAMetaEventOfTheCurrentSequenceIsDelivered() {
        var use = new RecordingUse();
        var run = start(use);
        send(addedListeners.getLast(), MARKER_TYPE);
        assertThat(use.messages).as("messages of the first sequence").hasSize(1);

        replace(run, newSequence());
        send(addedListeners.getLast(), MARKER_TYPE);

        assertThat(use.messages).as("messages after a replacement").hasSize(2);
    }

    @ParameterizedTest(name = "type {0}")
    @ValueSource(ints = {MARKER_TYPE, MidiMetaMessageTypes.END_OF_TRACK})
    void testAMetaEventOfAnEarlierRunIsNotDelivered(int type) {
        var use = new RecordingUse();
        start(use);
        var staleListener = addedListeners.getLast();
        start(use);
        var endCountBefore = use.endCount;

        send(staleListener, type);

        assertThat(use.messages).as("messages").isEmpty();
        assertThat(use.endCount).as("ends").isEqualTo(endCountBefore);
    }

    @ParameterizedTest(name = "type {0}")
    @ValueSource(ints = {MARKER_TYPE, MidiMetaMessageTypes.END_OF_TRACK})
    void testAMetaEventOfTheSequenceBeforeAReplacementIsNotDelivered(int type) {
        var use = new RecordingUse();
        var run = start(use);
        var staleListener = addedListeners.getLast();
        replace(run, newSequence());

        send(staleListener, type);

        assertThat(use.messages).as("messages").isEmpty();
        assertThat(use.endCount).as("ends").isZero();
    }

    private Run start(Use use) {
        var run = GuiActionRunner.execute(() -> player.start(use, sequence, Passes.ONE));
        assertThat(run).isNotNull();

        return run;
    }

    private static void stop(Run run) {
        GuiActionRunner.execute(run::stop);
    }

    private static void replace(Run run, Sequence replacement) {
        GuiActionRunner.execute(() -> run.replaceSequence(replacement, Passes.ONE));
    }

    /** Sends an event as the sequencer does, on another thread, and waits until the player handled it. */
    private static void send(MetaEventListener listener, int type) {
        listener.meta(metaMessage(type));
        GuiActionRunner.execute(() -> {});
    }

    private Sequence refusedSequence() throws InvalidMidiDataException {
        var refused = newSequence();
        doThrow(new InvalidMidiDataException("refused by the test")).when(sequencer).setSequence(refused);

        return refused;
    }

    private static Sequence newSequence() {
        try {
            return new Sequence(Sequence.PPQ, TICKS_PER_QUARTER);
        } catch (InvalidMidiDataException e) {
            throw new AssertionError("cannot build a sequence", e);
        }
    }

    private static MetaMessage metaMessage(int type) {
        try {
            return new MetaMessage(type, new byte[0], 0);
        } catch (InvalidMidiDataException e) {
            throw new AssertionError("cannot build a meta message", e);
        }
    }

    /** Counts what it is told. */
    private static final class RecordingUse implements Use {

        private final List<MetaMessage> messages = new ArrayList<>();
        private int endCount = 0;

        @Override
        public void metaMessageDidArrive(MetaMessage message) {
            messages.add(message);
        }

        @Override
        public void useDidEnd() {
            endCount++;
        }
    }
}
