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
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaEventListener;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;

import org.jspecify.annotations.Nullable;

import songscribe.midi.MidiMetaMessageTypes;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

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
        private final MidiDevices devices;

        private Run(Use use, MidiDevices devices) {
            this.use = use;
            this.devices = devices;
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
     * When the sequencer refuses the sequence, the use that held the sequencer has ended, and
     * {@code use} did not start.
     */
    public static void start(Use use, Sequence sequence, Passes passes) throws InvalidMidiDataException {
        var devices = requireDevices();
        var sequencer = devices.sequencer();
        endCurrentRun();
        NotePreview.stop();

        load(sequencer, sequence, 0, passes);
        holdFor(use, devices);

        devices.prepareForPlayback(Prefs.get(PrefsKey.PLAYBACK_VOLUME));
        sequencer.start();
    }

    /** Does nothing when {@code use} does not hold the sequencer. */
    public static void stop(Use use) {
        if (isPlaying(use)) {
            endCurrentRun();
        }
    }

    /**
     * Plays on from the same position in {@code sequence}, or from its end when it is shorter. When
     * the sequencer refuses the sequence, {@code use} still holds the sequencer, which is silent, so
     * the caller must stop it.
     *
     * @param use must hold the sequencer, and is not told that it ended
     */
    public static void replaceSequence(Use use, Sequence sequence, Passes passes) throws InvalidMidiDataException {
        var run = currentRun;

        if (run == null || run.use != use) {
            throw new IllegalStateException("Only the use that holds the sequencer can replace its sequence");
        }

        var devices = run.devices;
        var sequencer = devices.sequencer();
        var tickPosition = sequencer.getTickPosition();
        sequencer.stop();

        load(sequencer, sequence, tickPosition, passes);
        holdFor(use, devices);

        // Do not call prepareForPlayback() here. The General MIDI System On that it sends makes the Java
        // synthesizer silence every voice at once (SoftMainMixer.reset), which cuts off the release
        // of the notes that sounded.
        // The program is sent because the sequencer can resume past the Program Change at tick 0.
        devices.selectProgram(MidiController.chosenProgram());
        MidiController.applyVolumeFromPrefs();
        sequencer.start();
    }

    private static MidiDevices requireDevices() {
        var devices = MidiController.devices();

        if (devices == null) {
            throw new IllegalStateException("MIDI is not available");
        }

        return devices;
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

    private static void holdFor(Use use, MidiDevices devices) {
        var sequencer = devices.sequencer();

        if (currentRun != null) {
            sequencer.removeMetaEventListener(currentRun);
        }

        currentRun = new Run(use, devices);
        sequencer.addMetaEventListener(currentRun);
    }

    private static void endCurrentRun() {
        var endedRun = currentRun;

        if (endedRun == null) {
            return;
        }

        var sequencer = endedRun.devices.sequencer();
        sequencer.stop();
        sequencer.removeMetaEventListener(endedRun);
        currentRun = null;
        endedRun.use.useDidEnd();
    }
}
