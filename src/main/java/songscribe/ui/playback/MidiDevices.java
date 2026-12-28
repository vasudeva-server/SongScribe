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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequencer;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.midi.MidiProgram;

/**
 * The open MIDI devices. What is sent to them and what their sequencer plays both sound on the
 * soundbank that they were opened with.
 * <p>
 * They are opened on a thread of their own, and closed on whichever thread runs the exit tasks.
 */
final class MidiDevices {

    private static final Logger LOG = LoggerFactory.getLogger(MidiDevices.class);

    private final Synthesizer synthesizer;
    private final Receiver receiver;
    private final Sequencer sequencer;
    private final MidiController.InstrumentState.Loaded loaded;

    private MidiDevices(
            Synthesizer synthesizer,
            Receiver receiver,
            Sequencer sequencer,
            MidiController.InstrumentState.Loaded loaded
    ) {
        this.synthesizer = synthesizer;
        this.receiver = receiver;
        this.sequencer = sequencer;
        this.loaded = loaded;
    }

    /**
     * Leaves no device open when it throws. No volume is set on the devices that it returns, so set
     * one before anything sounds.
     */
    static MidiDevices open(Soundbank soundbank) throws MidiUnavailableException {
        Synthesizer openedSynthesizer = null;
        Receiver openedReceiver = null;
        Sequencer openedSequencer = null;
        var isComplete = false;

        try {
            openedSynthesizer = openSynthesizerWithSoundbank(soundbank);
            openedReceiver = openedSynthesizer.getReceiver();

            // Use an unconnected sequencer and wire it to our synthesizer,
            // so both note preview and playback use the same soundfont.
            openedSequencer = MidiSystem.getSequencer(false);
            openedSequencer.getTransmitter().setReceiver(openedReceiver);
            openedSequencer.open();

            var output = new MidiOutput(openedReceiver);
            output.reset();
            var preview = new NotePreview(output);
            var player = new SequencePlayer(openedSequencer, output, preview);
            var loaded = new MidiController.InstrumentState.Loaded(
                loadedInstruments(openedSynthesizer), output, player, preview);
            var devices = new MidiDevices(openedSynthesizer, openedReceiver, openedSequencer, loaded);
            isComplete = true;
            return devices;
        } finally {
            if (!isComplete) {
                closeDevices(openedSequencer, openedReceiver, openedSynthesizer);
            }
        }
    }

    MidiController.InstrumentState.Loaded loaded() {
        return loaded;
    }

    void close() {
        closeDevices(sequencer, receiver, synthesizer);
    }

    /**
     * Only the General MIDI bank: a soundbank's other banks reuse its program numbers, and a
     * program number is what selects an instrument.
     *
     * @return sorted by name
     */
    private static List<MidiController.Instrument> loadedInstruments(Synthesizer synthesizer) {
        return Arrays.stream(synthesizer.getLoadedInstruments())
            .filter(instrument -> instrument.getPatch().getBank() == MidiProgram.GENERAL_MIDI_BANK)
            .map(instrument -> new MidiController.Instrument(
                instrument.getName(), new MidiProgram(instrument.getPatch().getProgram())))
            .sorted(Comparator.comparing(MidiController.Instrument::name))
            .toList();
    }

    private static Synthesizer openSynthesizerWithSoundbank(
            Soundbank soundbank
    ) throws MidiUnavailableException {
        var defaultSynthesizer = MidiSystem.getSynthesizer();

        if (tryOpenWithSoundbank(defaultSynthesizer, soundbank)) {
            return defaultSynthesizer;
        }

        for (var synthesizer : findAllSynthesizers()) {
            if (tryOpenWithSoundbank(synthesizer, soundbank)) {
                return synthesizer;
            }
        }

        throw new MidiUnavailableException("No synthesizer could load the soundbank");
    }

    /** @return whether the synthesizer is open with the soundbank; it is closed when it is not */
    private static boolean tryOpenWithSoundbank(Synthesizer synthesizer, Soundbank soundbank) {
        try {
            synthesizer.open();

            // Unload default instruments to avoid mapping conflicts
            var defaultSoundbank = synthesizer.getDefaultSoundbank();

            if (defaultSoundbank != null) {
                try {
                    synthesizer.unloadAllInstruments(defaultSoundbank);
                } catch (Exception ignored) {}
            }

            if (!synthesizer.loadAllInstruments(soundbank)) {
                throw new IllegalStateException("loadAllInstruments returned false");
            }

            LOG.info("Loaded soundfont: {} into synth: {}",
                    soundbank.getName(), synthesizer.getDeviceInfo().getName());

            return true;
        } catch (Exception e) {
            LOG.warn("Synthesizer {} could not load the soundbank", synthesizer.getDeviceInfo().getName(), e);

            try {
                synthesizer.close();
            } catch (Exception ignored) {}

            return false;
        }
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

    private static void closeDevices(
            @Nullable Sequencer sequencer,
            @Nullable Receiver receiver,
            @Nullable Synthesizer synthesizer
    ) {
        // The sequencer closes first. When it closes during playback, its thread sends "all notes
        // off", and a receiver that is already closed throws on that thread.
        if (sequencer != null) {
            sequencer.close();
        }

        if (receiver != null) {
            receiver.close();
        }

        if (synthesizer != null) {
            synthesizer.close();
        }
    }
}
