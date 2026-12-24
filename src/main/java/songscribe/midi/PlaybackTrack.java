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

package songscribe.midi;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

import songscribe.dom.Key;
import songscribe.dom.NoteValue;
import songscribe.dom.QuarterNotesPerMinute;

/**
 * The one track of a sequence under construction, at {@link NoteValue#TICKS_PER_QUARTER} ticks per
 * quarter note, on one channel.
 *
 * <p>Events that share a tick play in the order in which they are written.
 */
public final class PlaybackTrack {

    private static final BigInteger MICROSECONDS_PER_MINUTE = BigInteger.valueOf(60_000_000);
    private static final int PERCENT = 100;

    /** {@code mi} byte for a MIDI key signature meta-event: every SongScribe key is major. */
    private static final byte MAJOR_MODE = 0;

    private static final int CHANNEL = 0;

    private static final int BANK_SELECT_MSB_CONTROLLER = 0;
    private static final int BANK_SELECT_LSB_CONTROLLER = 32;
    private static final int MELODIC_BANK = 0;

    private static final int EXPRESSION_CONTROLLER = 11;
    private static final int EXPRESSION_MAX = 127;

    private static final int PARAMETER_MSB_CONTROLLER = 101;
    private static final int PARAMETER_LSB_CONTROLLER = 100;
    private static final int DATA_ENTRY_MSB_CONTROLLER = 6;
    private static final int DATA_ENTRY_LSB_CONTROLLER = 38;
    private static final int PITCH_BEND_RANGE_PARAMETER = 0;

    private static final int PITCH_BEND_CENTER = 8192;
    private static final int PITCH_BEND_MAX = 16383;

    private static final int DATA_BITS = 7;
    private static final int DATA_MASK = 0x7F;

    private static final int SLIDE_STEP_TICKS = 2;

    /** No slide has set the range of the channel yet. */
    private static final int BEND_RANGE_UNSET = 0;

    private final Sequence sequence;
    private final Track track;

    private int bendRangeSemitones = BEND_RANGE_UNSET;
    private boolean isBent = false;
    private boolean isSoftened = false;

    public PlaybackTrack() throws InvalidMidiDataException {
        sequence = new Sequence(Sequence.PPQ, NoteValue.TICKS_PER_QUARTER);
        track = sequence.createTrack();
    }

    /**
     * Call before {@link #selectInstrument} to get the General MIDI instrument: a program change
     * selects from the bank that was last selected, which can be a bank of variations.
     */
    void selectMelodicBank() throws InvalidMidiDataException {
        addControlChange(Tick.START, BANK_SELECT_MSB_CONTROLLER, MELODIC_BANK);
        addControlChange(Tick.START, BANK_SELECT_LSB_CONTROLLER, MELODIC_BANK);
    }

    public void selectInstrument(MidiProgram program) throws InvalidMidiDataException {
        addShort(Tick.START, ShortMessage.PROGRAM_CHANGE, program.number(), 0);
    }

    /**
     * @effects from {@code tick} on, the sequence plays at {@code quarterNotesPerMinute} scaled
     *     by {@code playbackTempo}: the MIDI tempo is the length of one quarter note at that speed,
     *     to the nearest microsecond
     * @param quarterNotesPerMinute {@linkplain QuarterNotesPerMinute#isInRange() in range}: MIDI
     *                              holds a tempo in three bytes, and a speed outside the range
     *                              gives a tempo that does not fit them at some
     *                              {@link PlaybackTempo}
     */
    public void setTempo(
        Tick tick,
        QuarterNotesPerMinute quarterNotesPerMinute,
        PlaybackTempo playbackTempo
    ) throws InvalidMidiDataException {
        var playedSpeed = quarterNotesPerMinute.scaledBy(playbackTempo.percent(), PERCENT);
        var midiTempo = new BigDecimal(MICROSECONDS_PER_MINUTE.multiply(playedSpeed.denominator()))
            .divide(new BigDecimal(playedSpeed.numerator()), 0, RoundingMode.HALF_UP)
            .intValueExact();

        addMeta(
            tick,
            MidiMetaMessageTypes.SET_TEMPO,
            (byte) (midiTempo >> 16),
            (byte) (midiTempo >> 8),
            (byte) midiTempo);
    }

    void setKey(Tick tick, Key key) throws InvalidMidiDataException {
        addMeta(tick, MidiMetaMessageTypes.KEY_SIGNATURE, (byte) key.fifths(), MAJOR_MODE);
    }

    void mark(Tick tick, PlayingNoteMarker marker) throws InvalidMidiDataException {
        add(tick, marker.toMessage());
    }

    public void strike(Tick tick, int pitch, Velocity velocity) throws InvalidMidiDataException {
        restoreAfterSlide(tick);
        addShort(tick, ShortMessage.NOTE_ON, pitch, velocity.value());
    }

    public void release(Tick tick, int pitch) throws InvalidMidiDataException {
        addShort(tick, ShortMessage.NOTE_OFF, pitch, 0);
    }

    /**
     * Where the shape ends away from the struck pitch or the full loudness, the channel stays there
     * until the next strike or slide. A slide that starts a note is written before the strike.
     *
     * @param lengthTicks 0 or less writes nothing
     */
    void slide(Tick tick, int lengthTicks, SlideShape shape) throws InvalidMidiDataException {
        if (lengthTicks <= 0) {
            return;
        }

        restoreAfterSlide(tick);
        setBendRange(tick, (int) Math.max(1, Math.ceil(shape.semitones().largestMagnitude())));

        for (var elapsed = 0; elapsed < lengthTicks; elapsed += SLIDE_STEP_TICKS) {
            addSlideStep(tick.plus(elapsed), shape, (double) elapsed / lengthTicks);
        }

        addSlideStep(tick.plus(lengthTicks), shape, 1);

        isBent = shape.semitones().end() != 0;
        isSoftened = shape.expression().end() != SlideShape.FULL_EXPRESSION;
    }

    /**
     * Completes the sequence. Write nothing after this.
     *
     * @param tick where playback stops, which is what the end of a sequence does; not before any
     *     event that was written, and it can be later than the last release
     * @effects the channel is left with no pitch bend and at full loudness, so a sequence that
     *     loops starts clean
     */
    public Sequence end(Tick tick) throws InvalidMidiDataException {
        restoreAfterSlide(tick);
        addMeta(tick, MidiMetaMessageTypes.END_OF_TRACK);

        return sequence;
    }

    /**
     * The channel is not restored at the release of the note that slid: the synthesizer lets the
     * note die away after it, so the listener would hear the pitch snap back.
     */
    private void restoreAfterSlide(Tick tick) throws InvalidMidiDataException {
        if (isBent) {
            addPitchBend(tick, 0);
            isBent = false;
        }

        if (isSoftened) {
            addExpression(tick, SlideShape.FULL_EXPRESSION);
            isSoftened = false;
        }
    }

    private void setBendRange(Tick tick, int semitones) throws InvalidMidiDataException {
        if (semitones == bendRangeSemitones) {
            return;
        }

        bendRangeSemitones = semitones;
        addControlChange(tick, PARAMETER_MSB_CONTROLLER, PITCH_BEND_RANGE_PARAMETER);
        addControlChange(tick, PARAMETER_LSB_CONTROLLER, PITCH_BEND_RANGE_PARAMETER);
        addControlChange(tick, DATA_ENTRY_MSB_CONTROLLER, semitones);
        addControlChange(tick, DATA_ENTRY_LSB_CONTROLLER, 0);
    }

    private void addSlideStep(Tick tick, SlideShape shape, double time) throws InvalidMidiDataException {
        if (!shape.semitones().isConstant()) {
            addPitchBend(tick, shape.semitonesAt(time) / bendRangeSemitones);
        }

        if (!shape.expression().isConstant()) {
            addExpression(tick, shape.expressionAt(time));
        }
    }

    /**
     * @param shareOfRange -1 to 1
     */
    private void addPitchBend(Tick tick, double shareOfRange) throws InvalidMidiDataException {
        // The center is not the middle of the values: a bend up has one step less than a bend down.
        var value = Math.clamp(
            Math.round(PITCH_BEND_CENTER + shareOfRange * PITCH_BEND_CENTER), 0, PITCH_BEND_MAX);

        addShort(tick, ShortMessage.PITCH_BEND, value & DATA_MASK, value >> DATA_BITS);
    }

    private void addExpression(Tick tick, double share) throws InvalidMidiDataException {
        addControlChange(tick, EXPRESSION_CONTROLLER, (int) Math.round(share * EXPRESSION_MAX));
    }

    private void addControlChange(Tick tick, int controller, int value) throws InvalidMidiDataException {
        addShort(tick, ShortMessage.CONTROL_CHANGE, controller, value);
    }

    private void addShort(Tick tick, int command, int data1, int data2) throws InvalidMidiDataException {
        add(tick, new ShortMessage(command, CHANNEL, data1, data2));
    }

    private void addMeta(Tick tick, int type, byte... data) throws InvalidMidiDataException {
        add(tick, new MetaMessage(type, data, data.length));
    }

    private void add(Tick tick, MidiMessage message) {
        track.add(new MidiEvent(message, tick.value()));
    }
}
