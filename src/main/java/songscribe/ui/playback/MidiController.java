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

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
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
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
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
 */
@SuppressWarnings("StaticNonFinalField")
public final class MidiController {

    private static final Logger LOG = LoggerFactory.getLogger(MidiController.class);

    // The thread that opens MIDI stores it, and the EDT and the shutdown hook read it.
    private static volatile @Nullable MidiDevices devices = null;

    private static final ValueProperty<InstrumentState> instruments =
        new ValueProperty<InstrumentState>(new InstrumentState.Loading());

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
         * Call it on the EDT.
         *
         * @param chosen a value of {@link PrefsKey#INSTRUMENT}, which can name an instrument that is
         *     not loaded
         * @return the default of the preference when the loaded instruments do not include
         *     {@code chosen}, as when the preference was stored with another sound file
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
         * @param instruments sorted by name, never empty, and no two with one program
         */
        record Loaded(List<Instrument> instruments) implements InstrumentState {

            public Loaded {
                if (instruments.isEmpty()) {
                    throw new IllegalArgumentException("A loaded soundbank holds an instrument");
                }

                instruments = List.copyOf(instruments);
            }

            @Override
            public MidiProgram programFor(MidiProgram chosen) {
                var isLoaded = instruments.stream().anyMatch(instrument -> instrument.program().equals(chosen));
                return isLoaded ? chosen : Prefs.getDefault(PrefsKey.INSTRUMENT);
            }
        }
    }

    private MidiController() {}

    private static final String SOUNDFONT_RESOURCE = "/soundfonts/FluidR3_GM.sf2";

    /**
     * @return {@code null} until MIDI opens, and for good when it cannot open. Once it is not null it
     *     stays the same object, and it is not null when {@link #isAvailable} is true.
     */
    static @Nullable MidiDevices devices() {
        return devices;
    }

    private static void openMidi(Consumer<? super StartupError> reportError) {
        var soundbank = loadBundledSoundbank();

        if (soundbank == null) {
            reportError.accept(new StartupError.Fatal(Strings.get(Strings.ALERT_SOUND_MISSING)));
            publishInstruments(new InstrumentState.Unavailable());
            return;
        }

        MidiDevices openedDevices;

        try {
            openedDevices = MidiDevices.open(soundbank);
        } catch (Exception e) {
            LOG.warn("MIDI initialization failed", e);
            reportError.accept(new StartupError.Warning(
                Strings.ALERT_TITLE_SOUND,
                LocalizedMessage.of(Strings.ALERT_SOUND_INIT_FAILED)
            ));
            publishInstruments(new InstrumentState.Unavailable());
            return;
        }

        devices = openedDevices;
        LOG.info("MIDI initialized");

        // A preview can sound before the first playback, and only a playback applies the volume itself.
        SwingUtilities.invokeLater(MidiController::applyVolumeFromPrefs);
        publishInstruments(openedDevices.loaded());
    }

    /**
     * Read and observe it on the EDT only.
     */
    public static ObservableValue<InstrumentState> instruments() {
        return instruments;
    }

    /**
     * Call it on the EDT.
     *
     * @return the instrument of {@link PrefsKey#INSTRUMENT}, or the default of the preference when
     *     the loaded instruments do not include it
     */
    public static MidiProgram chosenProgram() {
        return instruments.get().programFor(Prefs.get(PrefsKey.INSTRUMENT));
    }

    private static void publishInstruments(InstrumentState state) {
        // MIDI opens on its own thread, and the binding framework is EDT-only.
        SwingUtilities.invokeLater(() -> {
            instruments.set(state);

            // Commands start out disabled for want of MIDI, so only its arrival changes them.
            if (state instanceof InstrumentState.Loaded) {
                MessageCenter.post(new MidiAvailabilityDidChangeNotification());
            }
        });
    }

    /** Call it on the EDT. */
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
    public static CountDownLatch openMidiAsync(Consumer<? super StartupError> reportError) {
        var ready = new CountDownLatch(1);
        Shutdown.registerJVMTask("midi", MidiController::closeMidi);
        var thread = new Thread(() -> {
            try {
                openMidi(reportError);
            } finally {
                ready.countDown();
            }
        }, "midi-init");
        thread.setDaemon(true);
        thread.start();
        return ready;
    }

    /** Loading from a File is more reliable than from an InputStream. */
    private static @Nullable Soundbank loadBundledSoundbank() {
        try {
            var sf2File = extractSoundfontToTempFile(SOUNDFONT_RESOURCE);
            return MidiSystem.getSoundbank(sf2File);
        } catch (FileNotFoundException e) {
            LOG.warn("Bundled soundfont not found: {}", SOUNDFONT_RESOURCE);
        } catch (InvalidMidiDataException | IOException e) {
            LOG.warn("Failed to load bundled soundfont", e);
        }

        return null;
    }

    private static File extractSoundfontToTempFile(String resourcePath)
            throws IOException, FileNotFoundException {
        try (var in = MidiController.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new FileNotFoundException(
                        "Resource not found on classpath: " + resourcePath
                );
            }

            var tmp = Files.createTempFile("soundfont-", ".sf2");
            tmp.toFile().deleteOnExit();
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            return tmp.toFile();
        }
    }

    /** Call it on the EDT. */
    static void applyVolumeFromPrefs() {
        var openDevices = devices;

        if (openDevices != null) {
            openDevices.setVolume(Prefs.get(PrefsKey.PLAYBACK_VOLUME));
        }
    }

    private static void closeMidi() {
        var openDevices = devices;

        if (openDevices != null) {
            openDevices.close();
        }

        LOG.info("MIDI resources released");
    }
}
