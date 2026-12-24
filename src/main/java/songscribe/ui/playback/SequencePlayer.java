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

import java.awt.EventQueue;
import java.util.concurrent.TimeUnit;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaEventListener;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.midi.MidiMetaMessageTypes;

/**
 * Shares the one sequencer of the application among everything that plays a sequence, so that two
 * of them can never drive it at once.
 * <p>
 * Use it on the EDT only. It calls each {@link Use} on the EDT.
 * <p>
 * One use at a time holds the sequencer. A start ends the use that holds it, even when the same use
 * starts again. Each use that started gets exactly one report of its end, also when it stops itself.
 */
public final class SequencePlayer {

    private static final Logger LOG = LoggerFactory.getLogger(SequencePlayer.class);

    // Generous relative to the sub-millisecond wait actually observed.
    private static final long SEQUENCER_STOP_TIMEOUT_MILLIS = 250;

    private static @Nullable Run currentRun = null;

    public enum Passes {
        ONE,
        ENDLESS
    }

    /** One of the things that play a sequence. It is told apart from the others by identity. */
    public interface Use {

        /**
         * @param message from the sequence of this use. The end of the sequence arrives as
         *     {@link #useDidEnd} instead.
         */
        default void metaMessageDidArrive(MetaMessage message) {
        }

        /**
         * The use no longer holds the sequencer: its sequence ended, it stopped, or a use started.
         */
        void useDidEnd();
    }

    /**
     * The sequencer copies its list of listeners when it queues an event, so an event that is queued
     * for one run never reaches the listener of a later one.
     */
    private static final class Run implements MetaEventListener {

        private final Use use;

        private Run(Use use) {
            this.use = use;
        }

        /** The sequencer calls this on a thread of its own. */
        @Override
        public void meta(MetaMessage message) {
            EventQueue.invokeLater(() -> deliver(message));
        }

        private void deliver(MetaMessage message) {
            // A stop or a start can run on the EDT between the event and its delivery.
            if (this != currentRun) {
                return;
            }

            if (message.getType() == MidiMetaMessageTypes.END_OF_TRACK) {
                endCurrentRun();
            } else {
                use.metaMessageDidArrive(message);
            }
        }
    }

    private SequencePlayer() {
    }

    public static boolean isPlaying(Use use) {
        return currentRun != null && currentRun.use == use;
    }

    /**
     * Plays from the beginning of {@code sequence}. {@link MidiController#isAvailable} must be true.
     *
     * @throws InvalidMidiDataException when the sequencer refuses the sequence. The use that held the
     *     sequencer has ended, and {@code use} did not start.
     */
    public static void start(Use use, Sequence sequence, Passes passes) throws InvalidMidiDataException {
        var sequencer = requireSequencer();
        endCurrentRun();
        awaitStopped(sequencer);

        load(sequencer, sequence, 0, passes);
        holdFor(use, sequencer);

        MidiController.reinitChannels();
        MidiController.applyVolumeFromPrefs();
        sequencer.start();
    }

    /** Does nothing when {@code use} does not hold the sequencer. */
    public static void stop(Use use) {
        if (isPlaying(use)) {
            endCurrentRun();
        }
    }

    /**
     * Plays on from the same position in {@code sequence}, or from its end when it is shorter.
     *
     * @param use must hold the sequencer, and is not told that it ended
     * @throws InvalidMidiDataException when the sequencer refuses the sequence. {@code use} still holds
     *     the sequencer, which is silent, so the caller must stop it.
     */
    public static void replaceSequence(Use use, Sequence sequence, Passes passes) throws InvalidMidiDataException {
        if (!isPlaying(use)) {
            throw new IllegalStateException("Only the use that holds the sequencer can replace its sequence");
        }

        var sequencer = requireSequencer();
        var tickPosition = sequencer.getTickPosition();
        sequencer.stop();
        awaitStopped(sequencer);

        load(sequencer, sequence, tickPosition, passes);
        holdFor(use, sequencer);

        // Skip reinitChannels() here — the GM System On reset invalidates the
        // SoftSynthesizer's receiver while the sequencer thread is still sending
        // notes-off. Just restore the instrument and volume directly.
        MidiController.setPlaybackInstrument(MidiController.chosenProgram());
        MidiController.applyVolumeFromPrefs();
        sequencer.start();
    }

    private static Sequencer requireSequencer() {
        var sequencer = MidiController.sequencer;

        if (sequencer == null) {
            throw new IllegalStateException("MIDI is not available");
        }

        return sequencer;
    }

    private static void load(
        Sequencer sequencer,
        Sequence sequence,
        long tickPosition,
        Passes passes
    ) throws InvalidMidiDataException {
        sequencer.setSequence(sequence);
        sequencer.setTickPosition(Math.min(tickPosition, sequencer.getTickLength()));
        sequencer.setLoopCount(passes == Passes.ENDLESS ? Sequencer.LOOP_CONTINUOUSLY : 0);
    }

    private static void holdFor(Use use, Sequencer sequencer) {
        if (currentRun != null) {
            sequencer.removeMetaEventListener(currentRun);
        }

        currentRun = new Run(use);
        sequencer.addMetaEventListener(currentRun);
    }

    private static void endCurrentRun() {
        var endedRun = currentRun;

        if (endedRun == null) {
            return;
        }

        var sequencer = requireSequencer();
        sequencer.stop();
        sequencer.removeMetaEventListener(endedRun);
        currentRun = null;
        endedRun.use.useDidEnd();
    }

    /**
     * {@link Sequencer#stop()} is asynchronous: without this gate, loading and starting a
     * sequence can race with the winding-down play thread, causing missed note-offs or silence.
     * The deadline only keeps a wedged sequencer from freezing the EDT; proceeding after it
     * reopens the race.
     */
    private static void awaitStopped(Sequencer sequencer) {
        var deadlineNanos =
            System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(SEQUENCER_STOP_TIMEOUT_MILLIS);

        while (sequencer.isRunning()) {
            // Subtract rather than compare, so the check survives nanoTime's wraparound.
            if (System.nanoTime() - deadlineNanos >= 0) {
                LOG.warn(
                    "Sequencer still running {} ms after stop(); continuing anyway",
                    SEQUENCER_STOP_TIMEOUT_MILLIS
                );
                return;
            }

            Thread.onSpinWait();
        }
    }
}
