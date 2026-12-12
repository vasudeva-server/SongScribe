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
import javax.sound.midi.Track;

import songscribe.dom.Key;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.ui.playback.MidiMetaMessageTypes;

/**
 * Factory for common MIDI events shared across the playback, sequence-building,
 * and instrument-preview code paths.
 */
public final class MidiEventFactory {

    private static final BigInteger MICROSECONDS_PER_MINUTE = BigInteger.valueOf(60_000_000);
    private static final int PERCENT = 100;

    private static final int TEMPO_MESSAGE_LENGTH = 3;
    private static final int KEY_SIGNATURE_MESSAGE_LENGTH = 2;

    /** {@code mi} byte for a MIDI key signature meta-event: every SongScribe key is major. */
    private static final byte MAJOR_MODE = 0;

    private MidiEventFactory() {
    }

    /**
     * The event holds the length of one quarter note at {@code quarterNotesPerMinute} scaled by
     * {@code playbackTempo}, to the nearest microsecond.
     *
     * @param quarterNotesPerMinute {@linkplain QuarterNotesPerMinute#isInRange() in range}: MIDI
     *                              holds a tempo in three bytes, and a speed outside the range
     *                              gives a tempo that does not fit them at some
     *                              {@link PlaybackTempo}
     */
    public static void addTempoEvent(
        Track track,
        int ticks,
        QuarterNotesPerMinute quarterNotesPerMinute,
        PlaybackTempo playbackTempo
    ) throws InvalidMidiDataException {
        var playedSpeed = quarterNotesPerMinute.scaledBy(playbackTempo.percent(), PERCENT);
        var midiTempo = new BigDecimal(MICROSECONDS_PER_MINUTE.multiply(playedSpeed.denominator()))
            .divide(new BigDecimal(playedSpeed.numerator()), 0, RoundingMode.HALF_UP)
            .intValueExact();
        var tempoMessage = new MetaMessage();
        tempoMessage.setMessage(
            MidiMetaMessageTypes.SET_TEMPO,
            new byte[]{
                (byte) (midiTempo >> 16),
                (byte) (midiTempo >> 8),
                (byte) midiTempo,
            },
            TEMPO_MESSAGE_LENGTH
        );
        track.add(new MidiEvent(tempoMessage, ticks));
    }

    public static void addKeySignatureEvent(Track track, int ticks, Key key)
        throws InvalidMidiDataException {
        var keySignatureMessage = new MetaMessage();
        keySignatureMessage.setMessage(
            MidiMetaMessageTypes.KEY_SIGNATURE,
            new byte[]{
                (byte) key.fifths(),
                MAJOR_MODE,
            },
            KEY_SIGNATURE_MESSAGE_LENGTH
        );
        track.add(new MidiEvent(keySignatureMessage, ticks));
    }
}
