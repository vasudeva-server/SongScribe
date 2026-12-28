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

    /** A sequence, and how often the sequencer goes through it. */
    public sealed interface Script {

        Sequence sequence();

        /**
         * @param replacement ends after the repeat tick of this script, when this script has one
         */
        Script withSequence(Sequence replacement);

        /** One pass. */
        record Once(Sequence sequence) implements Script {

            @Override
            public Script withSequence(Sequence replacement) {
                return new Once(replacement);
            }
        }

        /**
         * Passes without end.
         *
         * @param repeatTick not negative, and before the end of the sequence; what is before it plays
         *     one time, and the rest over and over
         */
        record Endless(Sequence sequence, long repeatTick) implements Script {

            public Endless {
                if (repeatTick < 0 || repeatTick >= sequence.getTickLength()) {
                    throw new IllegalArgumentException(
                        "Repeat tick " + repeatTick + " is not inside a sequence of "
                            + sequence.getTickLength() + " ticks");
                }
            }

            @Override
            public Script withSequence(Sequence replacement) {
                return new Endless(replacement, repeatTick);
            }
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
        private final Script script;
        private LoadListener listener = new LoadListener();

        private Run(Use use, Script script) {
            this.use = use;
            this.script = script;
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
         * Plays on from the same position in {@code sequence}. The use is not told that it ended.
         * When the sequencer refuses the sequence, the run is still current and silent, so the caller
         * must stop it. A run that ended throws {@link IllegalStateException}.
         *
         * @param sequence lasts as many ticks as the one that it replaces, and each tick in it is the
         *     same place in the music
         */
        public void replaceSequence(Sequence sequence) throws InvalidMidiDataException {
            if (this != currentRun) {
                throw new IllegalStateException("A run that ended cannot replace its sequence");
            }

            var tickPosition = sequencer.getTickPosition();
            sequencer.stop();
            load(script.withSequence(sequence), tickPosition);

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
     * Plays from the beginning of the sequence of {@code script}. When the sequencer refuses the
     * sequence, the run that was current has ended, and there is no current run.
     */
    public Run start(Use use, Script script) throws InvalidMidiDataException {
        var earlierRun = currentRun;

        if (earlierRun != null) {
            earlierRun.stop();
        }

        preview.stop();
        load(script, 0);

        var run = new Run(use, script);
        currentRun = run;
        sequencer.addMetaEventListener(run.listener);

        output.prepareForPlayback(Prefs.get(PrefsKey.PLAYBACK_VOLUME));
        sequencer.start();

        return run;
    }

    private void load(Script script, long tickPosition) throws InvalidMidiDataException {
        sequencer.setSequence(script.sequence());
        sequencer.setTickPosition(tickPosition);

        switch (script) {
            case Script.Once _ -> sequencer.setLoopCount(0);
            case Script.Endless endless -> {
                // The sequencer checks the loop start against the loaded sequence, so this follows
                // setSequence.
                sequencer.setLoopStartPoint(endless.repeatTick());
                sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
            }
        }
    }
}
