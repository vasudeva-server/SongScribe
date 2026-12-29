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

import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Soundbank;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.error.UserMessage;
import songscribe.lifecycle.Shutdown;
import songscribe.message.MessageCenter;
import songscribe.message.notification.MidiAvailabilityDidChangeNotification;
import songscribe.midi.MidiProgram;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.StartupError;

/**
 * The synthesizer and the sequencer of the application. They open once in a process, on a thread of
 * their own, and close when the JVM shuts down. Until they are open, and for good when they cannot
 * open, nothing can sound.
 * <p>
 * Use it on the EDT only, except {@link #openMidiAsync}, which any thread can call.
 */
public final class MidiController {

    private static final Logger LOG = LoggerFactory.getLogger(MidiController.class);

    private static final ValueProperty<InstrumentState> instruments =
        new ValueProperty<InstrumentState>(new InstrumentState.Loading());

    // Never disposed: the observations live as long as the process.
    private static final Bindings PROCESS_BINDINGS = new Bindings();

    /**
     * An instrument the synthesizer has loaded from the soundbank's General MIDI bank.
     */
    public record Instrument(String name, MidiProgram program) {
    }

    /**
     * Whether the instruments a note can be played on are known yet. The state moves forward only:
     * from {@link Loading} to {@link Unavailable} or to {@link Loaded}, once.
     */
    public sealed interface InstrumentState {

        /**
         * @param chosen a value of {@link PrefsKey#INSTRUMENT}, which can name an instrument that is
         *     not loaded
         * @return {@code chosen} itself while no instruments are loaded, when nothing can sound
         */
        default MidiProgram programFor(MidiProgram chosen) {
            return chosen;
        }

        record Loading() implements InstrumentState {}

        /**
         * MIDI could not open, so no instrument can be played.
         */
        record Unavailable() implements InstrumentState {}

        /**
         * The devices are open, so a caller that has it can play.
         *
         * @param instruments sorted by name, never empty, and no two with one program
         */
        record Loaded(
            List<Instrument> instruments,
            MidiOutput output,
            SequencePlayer player,
            NotePreview preview
        ) implements InstrumentState {

            public Loaded {
                if (instruments.isEmpty()) {
                    throw new IllegalArgumentException("A loaded soundbank holds an instrument");
                }

                instruments = List.copyOf(instruments);
            }

            /**
             * @return the default of the preference when the loaded instruments do not include
             *     {@code chosen}, as when the preference was stored with another sound file
             */
            @Override
            public MidiProgram programFor(MidiProgram chosen) {
                var isLoaded = instruments.stream().anyMatch(instrument -> instrument.program().equals(chosen));
                return isLoaded ? chosen : Prefs.getDefault(PrefsKey.INSTRUMENT);
            }
        }
    }

    private MidiController() {}

    private static final String SOUNDFONT_RESOURCE = "/soundfonts/FluidR3_GM.sf2";

    private static void openMidi(MessageCenter messageCenter, Consumer<? super StartupError> reportError) {
        var soundbank = loadBundledSoundbank();

        if (soundbank == null) {
            reportError.accept(new StartupError.Fatal(new UserMessage(Strings.ALERT_SOUND_MISSING.get())));
            publishUnavailable();
            return;
        }

        MidiDevices devices;

        try {
            devices = MidiDevices.open(soundbank);
        } catch (Exception e) {
            LOG.warn("MIDI initialization failed", e);
            reportError.accept(new StartupError.Warning(
                Strings.ALERT_TITLE_SOUND,
                LocalizedMessage.of(Strings.ALERT_SOUND_INIT_FAILED)
            ));
            publishUnavailable();
            return;
        }

        // Before the state is published, so that an exit before the EDT runs that task still closes
        // the devices.
        Shutdown.registerJVMTask("midi", () -> {
            devices.close();
            LOG.info("MIDI resources released");
        });

        LOG.info("MIDI initialized");
        publishLoaded(messageCenter, devices.loaded());
    }

    public static ObservableValue<InstrumentState> instruments() {
        return instruments;
    }

    /**
     * @return the instrument that {@link InstrumentState#programFor} gives for
     *     {@link PrefsKey#INSTRUMENT}
     */
    public static MidiProgram chosenProgram() {
        return instruments.get().programFor(Prefs.get(PrefsKey.INSTRUMENT));
    }

    private static void publishLoaded(MessageCenter messageCenter, InstrumentState.Loaded loaded) {
        // MIDI opens on its own thread, and the binding framework is EDT-only.
        SwingUtilities.invokeLater(() -> {
            // Before the state is published, because a preview can sound as soon as it is, and only a
            // playback applies the volume itself.
            applyStoredVolume(loaded.output());
            PROCESS_BINDINGS.onNotify(
                Prefs.property(PrefsKey.PLAYBACK_VOLUME),
                () -> applyStoredVolume(loaded.output()));
            instruments.set(loaded);
            messageCenter.post(new MidiAvailabilityDidChangeNotification());
        });
    }

    private static void publishUnavailable() {
        // Commands start out disabled for want of MIDI, so only its arrival changes them, and this
        // posts no notification.
        SwingUtilities.invokeLater(() -> instruments.set(new InstrumentState.Unavailable()));
    }

    public static boolean isAvailable() {
        return instruments.get() instanceof InstrumentState.Loaded;
    }

    /**
     * Call it once in a process.
     *
     * @param reportError told when the sound cannot open, on the thread that opens it
     * @return a latch that reaches zero when initialization is complete, in success or failure. An
     *     EDT task that is queued after that sees the outcome.
     */
    public static CountDownLatch openMidiAsync(
        MessageCenter messageCenter,
        Consumer<? super StartupError> reportError
    ) {
        var ready = new CountDownLatch(1);
        var thread = new Thread(() -> {
            try {
                openMidi(messageCenter, reportError);
            } finally {
                ready.countDown();
            }
        }, "midi-init");
        thread.setDaemon(true);
        thread.start();
        return ready;
    }

    private static @Nullable Soundbank loadBundledSoundbank() {
        try (var stream = MidiController.class.getResourceAsStream(SOUNDFONT_RESOURCE)) {
            if (stream == null) {
                LOG.warn("Bundled soundfont not found: {}", SOUNDFONT_RESOURCE);
                return null;
            }

            // The Java sound bank readers call mark and reset, which the stream of a jar entry does
            // not support.
            return MidiSystem.getSoundbank(new BufferedInputStream(stream));
        } catch (InvalidMidiDataException | IOException e) {
            LOG.warn("Failed to load bundled soundfont", e);
            return null;
        }
    }

    private static void applyStoredVolume(MidiOutput output) {
        output.setVolume(Prefs.get(PrefsKey.PLAYBACK_VOLUME));
    }
}
