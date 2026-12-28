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
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequencer;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.SysexMessage;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.midi.ControlChange;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackChannel;

/**
 * The open MIDI devices. What is sent to them and what their sequencer plays both sound on the
 * soundbank that they were opened with.
 */
final class MidiDevices {

    private static final Logger LOG = LoggerFactory.getLogger(MidiDevices.class);

    private static final long NO_TIMESTAMP = -1;

    private static final int CENTER_PAN = 64;
    private static final int DEFAULT_REVERB_SEND = 35;
    private static final int DEFAULT_CHORUS_SEND = 10;

    // General MIDI System On, a universal non-real-time SysEx message from the MIDI 1.0 specification.
    private static final byte[] GENERAL_MIDI_SYSTEM_ON =
            {(byte) 0xF0, 0x7E, 0x7F, 0x09, 0x01, (byte) 0xF7};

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

            var loaded = new MidiController.InstrumentState.Loaded(loadedInstruments(openedSynthesizer));
            var devices = new MidiDevices(openedSynthesizer, openedReceiver, openedSequencer, loaded);
            devices.resetChannel();
            isComplete = true;
            return devices;
        } finally {
            if (!isComplete) {
                closeDevices(openedReceiver, openedSequencer, openedSynthesizer);
            }
        }
    }

    void send(MidiMessage message) {
        receiver.send(message, NO_TIMESTAMP);
    }

    /**
     * Call this before each playback, because the sequencer resets all controllers each time it
     * stops. It cuts off every note that sounds, and puts the {@link PlaybackChannel} back to its
     * start values, the instrument included, with {@code volume} as its volume. Select the instrument
     * after it, or play a sequence that selects one.
     */
    void prepareForPlayback(PlaybackVolume volume) {
        resetChannel();
        setVolume(volume);
    }

    void setVolume(PlaybackVolume volume) {
        try {
            send(PlaybackChannel.controlChange(ControlChange.VOLUME, volume.controllerValue()));
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot build the message that sets the volume", e);
        }
    }

    void selectProgram(MidiProgram program) {
        for (var message : program.selectionMessages()) {
            send(message);
        }
    }

    MidiController.InstrumentState.Loaded loaded() {
        return loaded;
    }

    /** Only {@link SequencePlayer} may drive it, because it keeps account of what holds it. */
    Sequencer sequencer() {
        return sequencer;
    }

    void close() {
        closeDevices(receiver, sequencer, synthesizer);
    }

    private void resetChannel() {
        try {
            var gmOn = new SysexMessage();
            gmOn.setMessage(GENERAL_MIDI_SYSTEM_ON, GENERAL_MIDI_SYSTEM_ON.length);
            send(gmOn);

            sendControlChange(ControlChange.BANK_SELECT_MSB, MidiProgram.GENERAL_MIDI_BANK);
            sendControlChange(ControlChange.BANK_SELECT_LSB, MidiProgram.GENERAL_MIDI_BANK);
            sendControlChange(ControlChange.PAN, CENTER_PAN);
            sendControlChange(ControlChange.EXPRESSION, PlaybackChannel.NORMAL_EXPRESSION);
            sendControlChange(ControlChange.REVERB_SEND, DEFAULT_REVERB_SEND);
            sendControlChange(ControlChange.CHORUS_SEND, DEFAULT_CHORUS_SEND);
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot build the messages that reset the channel", e);
        }
    }

    private void sendControlChange(ControlChange controller, int value) throws InvalidMidiDataException {
        send(PlaybackChannel.controlChange(controller, value));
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
        var candidates = new ArrayList<Synthesizer>();
        candidates.add(MidiSystem.getSynthesizer());
        candidates.addAll(findAllSynthesizers());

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
                LOG.warn("Synthesizer {} could not load the soundbank", synth.getDeviceInfo().getName(), e);

                try {
                    synth.close();
                } catch (Exception ignored) {}
            }
        }

        throw new MidiUnavailableException("No synthesizer could load the soundbank");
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
            @Nullable Receiver receiver,
            @Nullable Sequencer sequencer,
            @Nullable Synthesizer synthesizer
    ) {
        if (receiver != null) {
            receiver.close();
        }

        if (sequencer != null) {
            sequencer.close();
        }

        if (synthesizer != null) {
            synthesizer.close();
        }
    }
}
