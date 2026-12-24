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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.SysexMessage;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.lifecycle.Shutdown;
import songscribe.midi.ControlChange;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackChannel;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.MainFrame;

@SuppressWarnings("StaticNonFinalField")
public final class MidiController {

    private static final Logger LOG = LoggerFactory.getLogger(MidiController.class);

    /** Only {@link SequencePlayer} may drive it, because it keeps account of what holds it. */
    static volatile @Nullable Sequencer sequencer = null;
    static volatile @Nullable Receiver midiReceiver = null;
    private static volatile @Nullable Synthesizer synthesizer = null;
    private static boolean closed = false;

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

            /**
             * @param defaultProgram must be loaded
             * @return the program of a loaded instrument: {@code defaultProgram} when no loaded
             *     instrument has {@code storedNumber}, as when a preference was stored with another
             *     sound file or is damaged
             */
            public MidiProgram programFor(int storedNumber, MidiProgram defaultProgram) {
                return instruments.stream()
                    .map(Instrument::program)
                    .filter(program -> program.number() == storedNumber)
                    .findFirst()
                    .orElse(defaultProgram);
            }
        }
    }

    static final long NO_TIMESTAMP = -1;

    private MidiController() {}

    private static final String SOUNDFONT_RESOURCE = "/soundfonts/FluidR3_GM.sf2";

    private static final int MIDI_CHANNEL_COUNT = 16;
    private static final int MIDI_DATA_MAX = 127;
    private static final int DEFAULT_VOLUME = 100;
    private static final int CENTER_PAN = 64;
    private static final int DEFAULT_REVERB_SEND = 35;
    private static final int DEFAULT_CHORUS_SEND = 10;
    private static final float FULL_PERCENT = 100f;

    // General MIDI System On, a universal non-real-time SysEx message from the MIDI 1.0 specification.
    private static final byte[] GENERAL_MIDI_SYSTEM_ON =
            {(byte) 0xF0, 0x7E, 0x7F, 0x09, 0x01, (byte) 0xF7};

    public static void openMidi() {
        var soundbank = loadBundledSoundbank();

        if (soundbank == null) {
            MainFrame.enqueueStartupError(new MainFrame.StartupError.Fatal(Strings.get(Strings.ALERT_SOUND_MISSING)));
            publishInstruments(new InstrumentState.Unavailable());
            return;
        }

        Synthesizer openedSynthesizer = null;
        Receiver openedReceiver = null;
        Sequencer openedSequencer = null;
        InstrumentState.Loaded loaded;

        try {
            openedSynthesizer = openSynthesizerWithSoundbank(soundbank);
            openedReceiver = openedSynthesizer.getReceiver();
            initChannels(openedReceiver);

            // Use an unconnected sequencer and wire it to our synthesizer,
            // so both note preview and playback use the same soundfont.
            openedSequencer = MidiSystem.getSequencer(false);
            openedSequencer.getTransmitter().setReceiver(openedReceiver);
            openedSequencer.open();
            loaded = new InstrumentState.Loaded(loadedInstruments(openedSynthesizer));
        } catch (Exception e) {
            LOG.warn("MIDI initialization failed", e);
            closeDevices(openedReceiver, openedSequencer, openedSynthesizer);
            MainFrame.enqueueStartupError(new MainFrame.StartupError.Warning(
                Strings.ALERT_TITLE_SOUND,
                new LocalizedMessage(Strings.ALERT_SOUND_INIT_FAILED)
            ));
            publishInstruments(new InstrumentState.Unavailable());
            return;
        }

        synthesizer = openedSynthesizer;
        midiReceiver = openedReceiver;
        // Stored last: isAvailable() reads it on another thread, and true must mean that all are stored.
        sequencer = openedSequencer;
        LOG.info("MIDI initialized");

        // A preview can sound before the first playback, and only a playback applies the volume itself.
        SwingUtilities.invokeLater(MidiController::applyVolumeFromPrefs);
        publishInstruments(loaded);
    }

    /**
     * Read and observe it on the EDT only.
     */
    public static ObservableValue<InstrumentState> instruments() {
        return instruments;
    }

    /**
     * The instrument in the preferences. Call it on the EDT.
     */
    public static MidiProgram chosenProgram() {
        return programFor(Prefs.getInt(PrefsKey.INSTRUMENT));
    }

    /**
     * Call it on the EDT.
     *
     * @param storedNumber a value of {@link PrefsKey#INSTRUMENT}, which can be out of range or name an
     *     instrument that is not loaded
     * @return the default of the preference when {@code storedNumber} cannot be used
     */
    public static MidiProgram programFor(int storedNumber) {
        var defaultProgram = new MidiProgram(Prefs.getDefaultInt(PrefsKey.INSTRUMENT));

        if (instruments.get() instanceof InstrumentState.Loaded loaded) {
            return loaded.programFor(storedNumber, defaultProgram);
        }

        return MidiProgram.isValid(storedNumber) ? new MidiProgram(storedNumber) : defaultProgram;
    }

    /**
     * Only the General MIDI bank: a soundbank's other banks reuse its program numbers, and a
     * program number is what selects an instrument.
     */
    private static List<Instrument> loadedInstruments(Synthesizer opened) {
        return Arrays.stream(opened.getLoadedInstruments())
            .filter(instrument -> instrument.getPatch().getBank() == MidiProgram.GENERAL_MIDI_BANK)
            .map(instrument -> new Instrument(
                instrument.getName(), new MidiProgram(instrument.getPatch().getProgram())))
            .sorted(Comparator.comparing(Instrument::name))
            .toList();
    }

    /**
     * MIDI opens on its own thread, and the binding framework is EDT-only.
     */
    private static void publishInstruments(InstrumentState state) {
        SwingUtilities.invokeLater(() -> instruments.set(state));
    }

    public static boolean isAvailable() {
        return sequencer != null;
    }

    /** @return a latch that reaches zero when initialization is complete, in success or failure */
    public static CountDownLatch openMidiAsync() {
        var ready = new CountDownLatch(1);
        Shutdown.registerJVMTask("midi", MidiController::closeMidi);
        var thread = new Thread(() -> {
            try {
                openMidi();
            } finally {
                ready.countDown();
            }
        }, "midi-init");
        thread.setDaemon(true);
        thread.start();
        return ready;
    }

    private static Synthesizer openSynthesizerWithSoundbank(
            Soundbank soundbank
    ) throws MidiUnavailableException {
        var candidates = new ArrayList<Synthesizer>();
        candidates.add(MidiSystem.getSynthesizer());
        candidates.addAll(findAllSynthesizers());

        Exception lastError = null;

        for (var synth : candidates) {
            try {
                synth.open();

                // Unload default instruments to avoid mapping conflicts
                var defaultSb = synth.getDefaultSoundbank();

                if (defaultSb != null) {
                    try {
                        synth.unloadAllInstruments(defaultSb);
                    } catch (Exception ignored) {}
                }

                if (!synth.loadAllInstruments(soundbank)) {
                    throw new IllegalStateException("loadAllInstruments returned false");
                }

                LOG.info("Loaded soundfont: {} into synth: {}",
                        soundbank.getName(), synth.getDeviceInfo().getName());

                return synth;
            } catch (Exception e) {
                lastError = e;

                try {
                    synth.close();
                } catch (Exception ignored) {}
            }
        }

        //noinspection ConstantValue -- need for NullAway
        throw new MidiUnavailableException(
                "No synthesizer could load the soundbank" +
                (lastError != null ? ": " + lastError.getMessage() : "")
        );
    }

    private static List<Synthesizer> findAllSynthesizers() {
        var result = new ArrayList<Synthesizer>();

        for (var info : MidiSystem.getMidiDeviceInfo()) {
            try {
                var device = MidiSystem.getMidiDevice(info);

                if (device instanceof Synthesizer synth) {
                    result.add(synth);
                }
            } catch (Exception ignored) {}
        }

        return result;
    }

    /** Loading from a File is more reliable than from an InputStream. */
    private static @Nullable Soundbank loadBundledSoundbank() {
        try {
            var sf2File = extractSoundfontToTempFile(SOUNDFONT_RESOURCE);
            var soundbank = MidiSystem.getSoundbank(sf2File);

            if (soundbank == null) {
                LOG.warn("MidiSystem could not parse bundled soundfont");
                return null;
            }

            return soundbank;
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

    private static void initChannels(Receiver receiver) {
        try {
            var gmOn = new SysexMessage();
            gmOn.setMessage(GENERAL_MIDI_SYSTEM_ON, GENERAL_MIDI_SYSTEM_ON.length);
            receiver.send(gmOn, NO_TIMESTAMP);

            for (var channel = 0; channel < MIDI_CHANNEL_COUNT; channel++) {
                initChannel(receiver, channel);
            }
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to initialize MIDI channels", e);
        }
    }

    private static void initChannel(Receiver receiver, int channel)
            throws InvalidMidiDataException {
        cc(receiver, channel, ControlChange.BANK_SELECT_MSB, MidiProgram.GENERAL_MIDI_BANK);
        cc(receiver, channel, ControlChange.BANK_SELECT_LSB, MidiProgram.GENERAL_MIDI_BANK);
        cc(receiver, channel, ControlChange.VOLUME, DEFAULT_VOLUME);
        cc(receiver, channel, ControlChange.PAN, CENTER_PAN);
        cc(receiver, channel, ControlChange.EXPRESSION, PlaybackChannel.NORMAL_EXPRESSION);
        cc(receiver, channel, ControlChange.REVERB_SEND, DEFAULT_REVERB_SEND);
        cc(receiver, channel, ControlChange.CHORUS_SEND, DEFAULT_CHORUS_SEND);
    }

    private static void cc(
            Receiver receiver, int channel, ControlChange controller, int value
    ) throws InvalidMidiDataException {
        var msg = new ShortMessage();
        msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, controller.number(), value);
        receiver.send(msg, NO_TIMESTAMP);
    }

    /**
     * Call before each playback to counteract the sequencer's
     * automatic CC 121 (Reset All Controllers) sent when it stops.
     */
    static void reinitChannels() {
        if (midiReceiver != null) {
            initChannels(midiReceiver);
        }
    }

    /** Call it on the EDT. */
    static void applyVolumeFromPrefs() {
        if (midiReceiver == null) {
            return;
        }

        var volume = Prefs.getChoice(PrefsKey.PLAYBACK_VOLUME, PlaybackVolume.class);
        var midiValue = Math.round(volume.percent() / FULL_PERCENT * MIDI_DATA_MAX);

        try {
            for (var channel = 0; channel < MIDI_CHANNEL_COUNT; channel++) {
                cc(midiReceiver, channel, ControlChange.VOLUME, midiValue);
            }
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to set playback volume", e);
        }
    }

    /**
     * Sent so the correct instrument sounds even when the sequencer resumes past the Program
     * Change event at tick 0.
     */
    static void setPlaybackInstrument(MidiProgram program) {
        if (midiReceiver == null) {
            return;
        }

        try {
            selectInstrument(midiReceiver, program);
        } catch (InvalidMidiDataException e) {
            LOG.warn("Failed to set playback instrument", e);
        }
    }

    static void selectInstrument(Receiver receiver, MidiProgram program) throws InvalidMidiDataException {
        for (var message : program.selectionMessages()) {
            receiver.send(message, NO_TIMESTAMP);
        }
    }

    static void closeMidi() {
        if (closed) {
            return;
        }

        closed = true;
        closeDevices(midiReceiver, sequencer, synthesizer);
        LOG.info("MIDI resources released");
    }

    private static void closeDevices(
            @Nullable Receiver receiver,
            @Nullable Sequencer openedSequencer,
            @Nullable Synthesizer openedSynthesizer
    ) {
        if (receiver != null) {
            receiver.close();
        }

        if (openedSequencer != null) {
            openedSequencer.close();
        }

        if (openedSynthesizer != null) {
            openedSynthesizer.close();
        }
    }

    public static boolean isPlaying() {
        return ((sequencer != null) && sequencer.isRunning());
    }
}
