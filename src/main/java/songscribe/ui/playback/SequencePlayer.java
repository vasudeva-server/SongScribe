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
 * One {@link Run} at a time is current. A start ends the run that is current, even when the same use
 * starts again. The use of each run that started gets exactly one report of its end, also when the
 * use stops the run itself.
 */
public final class SequencePlayer {

    private final Sequencer sequencer;
    private final MidiOutput output;
    private final NotePreview preview;

    private @Nullable Run currentRun = null;

    SequencePlayer(Sequencer sequencer, MidiOutput output, NotePreview preview) {
        this.sequencer = sequencer;
        this.output = output;
        this.preview = preview;
    }

    /** How often the sequencer goes through a sequence. */
    public sealed interface Passes {

        Passes ONE = new One();

        /** The whole sequence, over and over. */
        Passes ENDLESS = new Endless(0);

        /** Where the second and each later pass begins. */
        long repeatTick();

        record One() implements Passes {

            @Override
            public long repeatTick() {
                return 0;
            }
        }

        /**
         * @param repeatTick not after the end of the sequence; what is before it plays one time
         */
        record Endless(long repeatTick) implements Passes {
        }
    }

    /** Listens to a run that it started. */
    public interface Use {

        /**
         * @param message from the sequence of the run. The end of the sequence arrives as
         *     {@link #useDidEnd} instead.
         */
        default void metaMessageDidArrive(MetaMessage message) {
        }

        /**
         * The run ended: its sequence ended, it was stopped, or another run started.
         */
        void useDidEnd();
    }

    /** One playback, from its start to its end. */
    public final class Run {

        private final Use use;
        private LoadListener listener = new LoadListener();
        private Passes passes;

        private Run(Use use, Passes passes) {
            this.use = use;
            this.passes = passes;
        }

        /** Does nothing once the run ended. */
        public void stop() {
            if (this != currentRun) {
                return;
            }

            sequencer.stop();
            sequencer.removeMetaEventListener(listener);
            currentRun = null;
            use.useDidEnd();
        }

        /**
         * Plays on from the same position in {@code sequence}, or from its end when it is shorter. A
         * position at or after the {@linkplain Passes#repeatTick repeat tick} keeps its distance
         * from that tick, and an earlier one does not pass the new repeat tick. The
         * use is not told that it ended. When the sequencer refuses the sequence, the run is still
         * current and silent, so the caller must stop it. A run that ended throws
         * {@link IllegalStateException}.
         */
        public void replaceSequence(Sequence sequence, Passes passes) throws InvalidMidiDataException {
            if (this != currentRun) {
                throw new IllegalStateException("A run that ended cannot replace its sequence");
            }

            var tickPosition = sequencer.getTickPosition();
            var oldRepeatTick = this.passes.repeatTick();
            var newPosition = tickPosition >= oldRepeatTick
                ? passes.repeatTick() + tickPosition - oldRepeatTick
                : Math.min(tickPosition, passes.repeatTick());
            sequencer.stop();
            load(sequence, newPosition, passes);
            this.passes = passes;

            sequencer.removeMetaEventListener(listener);
            listener = new LoadListener();
            sequencer.addMetaEventListener(listener);

            // Do not call prepareForPlayback() here. The General MIDI System On that it sends makes the
            // Java synthesizer silence every voice at once (SoftMainMixer.reset), which cuts off the
            // release of the notes that sounded.
            sequencer.start();
        }

        /**
         * Hears one loaded sequence. The sequencer copies its list of listeners when it queues an
         * event, so an event that is queued for one sequence never reaches the listener of a later one.
         */
        private final class LoadListener implements MetaEventListener {

            /** The sequencer calls this on a thread of its own. */
            @Override
            public void meta(MetaMessage message) {
                EventQueue.invokeLater(() -> deliver(message));
            }

            private void deliver(MetaMessage message) {
                // A stop, a start or a replacement can run on the EDT between the event and its delivery.
                if (Run.this != currentRun || this != listener) {
                    return;
                }

                if (message.getType() == MidiMetaMessageTypes.END_OF_TRACK) {
                    stop();
                } else {
                    use.metaMessageDidArrive(message);
                }
            }
        }
    }

    /**
     * Plays from the beginning of {@code sequence}. When the sequencer refuses the sequence, the run
     * that was current has ended, and there is no current run.
     */
    public Run start(Use use, Sequence sequence, Passes passes) throws InvalidMidiDataException {
        var earlierRun = currentRun;

        if (earlierRun != null) {
            earlierRun.stop();
        }

        preview.stop();
        load(sequence, 0, passes);

        var run = new Run(use, passes);
        currentRun = run;
        sequencer.addMetaEventListener(run.listener);

        output.prepareForPlayback(Prefs.get(PrefsKey.PLAYBACK_VOLUME));
        sequencer.start();

        return run;
    }

    private void load(Sequence sequence, long tickPosition, Passes passes) throws InvalidMidiDataException {
        sequencer.setSequence(sequence);
        sequencer.setTickPosition(Math.min(tickPosition, sequencer.getTickLength()));
        // The sequencer checks the loop start against the loaded sequence, so this follows setSequence.
        sequencer.setLoopStartPoint(passes.repeatTick());
        sequencer.setLoopCount(passes instanceof Passes.Endless ? Sequencer.LOOP_CONTINUOUSLY : 0);
    }
}
