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

package songscribe.midi;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.PlayOrder;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.Song;

/** Builds and reads a MIDI {@link Sequence} for a test. */
public final class MidiSequences {

    static final MidiProgram PIANO = new MidiProgram(0);

    /** Every written note sounds for its full length, at the written tempo, without repeats. */
    static final PlaybackSettings PLAIN_PLAYBACK = playing(PlayOrder.Repeats.NOT_TAKEN);

    /** Every written note sounds for its full length, at the written tempo, with repeats taken. */
    static final PlaybackSettings REPEATED_PLAYBACK = playing(PlayOrder.Repeats.TAKEN);

    private MidiSequences() {}

    /** Every written note sounds for its full length, at the written tempo. */
    static PlaybackSettings playing(PlayOrder.Repeats repeats) {
        return playing(PlaybackTempo.PERCENT_100, PlaybackNoteDuration.PERCENT_100, repeats);
    }

    /** Notes of the given share, at the written tempo, without repeats. */
    static PlaybackSettings playing(PlaybackNoteDuration noteDuration) {
        return playing(PlaybackTempo.PERCENT_100, noteDuration, PlayOrder.Repeats.NOT_TAKEN);
    }

    /** Playback on the piano. */
    static PlaybackSettings playing(
        PlaybackTempo tempo, PlaybackNoteDuration noteDuration, PlayOrder.Repeats repeats) {
        return new PlaybackSettings(PIANO, tempo, noteDuration, repeats);
    }

    /**
     * The sequence {@code song} plays under {@code settings}, from its first note to its last.
     *
     * @param song     the song to play
     * @param settings how the playback sounds the notes
     * @return the whole sequence
     * @throws InvalidMidiDataException if the builder produces data a sequence cannot hold
     */
    static Sequence playbackOf(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
        return MidiSequenceBuilder.build(song, settings, ElementLocation.SONG_START);
    }

    private static final long WHOLE_PERCENT = 100;

    /** The {@code percent} share of {@code ticks}, rounded down to a whole tick. */
    static long shareOf(long ticks, int percent) {
        return ticks * percent / WHOLE_PERCENT;
    }

    /**
     * A sounding note and the MIDI tempo in force when it strikes.
     *
     * @param pitch                  the note's pitch
     * @param microsecondsPerQuarter the tempo of the last tempo event before the note's note-on
     */
    record NoteSpeed(int pitch, int microsecondsPerQuarter) {}

    private static final int PITCH_BEND_CENTER = 8192;
    private static final int DATA_BITS = 7;

    private static final int BYTE_MASK = 0xFF;
    private static final int BITS_PER_BYTE = 8;

    private static final BigInteger MICROSECONDS_PER_MINUTE = BigInteger.valueOf(60_000_000L);
    private static final BigInteger PERCENT = BigInteger.valueOf(100);

    /**
     * The MIDI tempo of playing at {@code speed} under {@code playbackTempo}, from the MIDI
     * standard: the microseconds that one quarter note lasts at {@code speed} scaled by the
     * percentage.
     */
    static int expectedMicrosecondsPerQuarter(QuarterNotesPerMinute speed, PlaybackTempo playbackTempo) {
        var microseconds = MICROSECONDS_PER_MINUTE.multiply(speed.denominator()).multiply(PERCENT);
        var quarterNotesTimesPercent = speed.numerator().multiply(BigInteger.valueOf(playbackTempo.percent()));

        return new BigDecimal(microseconds)
            .divide(new BigDecimal(quarterNotesTimesPercent), 0, RoundingMode.HALF_UP)
            .intValueExact();
    }

    /**
     * Every sounding note of {@code sequence}, with the tempo in force at its note-on, in the
     * order the track holds them. A tempo event that shares a tick with a note-on and comes
     * before it in the track is in force for that note.
     */
    static List<NoteSpeed> noteSpeeds(Sequence sequence) {
        var speeds = new ArrayList<NoteSpeed>();
        @Nullable Integer microseconds = null;

        for (var event : events(sequence)) {
            var message = event.getMessage();

            if (message instanceof MetaMessage meta && isTempo(meta)) {
                microseconds = microsecondsOf(meta);
            } else if (message instanceof ShortMessage shortMessage && isSoundingNoteOn(shortMessage)) {
                if (microseconds == null) {
                    throw new AssertionError("Note " + shortMessage.getData1() + " strikes before any tempo event");
                }

                speeds.add(new NoteSpeed(shortMessage.getData1(), microseconds));
            }
        }

        return speeds;
    }

    /**
     * A note-on that sounds.
     *
     * @param tick      where it strikes
     * @param pitch     its pitch
     * @param velocity  how hard it strikes
     * @param bendSemitones the pitch bend in force when it strikes, in semitones
     * @param expression the value of the expression controller in force when it strikes
     */
    record Strike(long tick, int pitch, int velocity, double bendSemitones, int expression) {}

    /** A pitch bend, as the offset in semitones that the bend range in force gives it. */
    record Bend(long tick, double semitones) {}

    /** The expression controller of the channel, 0 to 127. */
    record Expression(long tick, int value) {}

    /** A marker of the element that playback reaches. */
    public record Mark(long tick, ElementLocation location) {}

    /** The note-ons that sound and the pitch bends, which share the bend range in force. */
    private record PitchEvents(List<Strike> strikes, List<Bend> bends) {}

    private static PitchEvents pitchEvents(Sequence sequence) {
        var strikes = new ArrayList<Strike>();
        var bends = new ArrayList<Bend>();
        var bendRange = 0;
        var bendSemitones = 0.0;
        @Nullable Integer expression = null;

        for (var event : events(sequence)) {
            if (!(event.getMessage() instanceof ShortMessage message)) {
                continue;
            }

            if (isController(message, ControlChange.DATA_ENTRY_MSB)) {
                bendRange = message.getData2();
            } else if (isController(message, ControlChange.EXPRESSION)) {
                expression = message.getData2();
            } else if (message.getCommand() == ShortMessage.PITCH_BEND) {
                bendSemitones = semitonesOf(message, bendRange);
                bends.add(new Bend(event.getTick(), bendSemitones));
            } else if (isSoundingNoteOn(message)) {
                if (expression == null) {
                    throw new AssertionError("Note " + message.getData1() + " strikes before any expression event");
                }

                strikes.add(new Strike(
                    event.getTick(), message.getData1(), message.getData2(), bendSemitones, expression));
            }
        }

        return new PitchEvents(strikes, bends);
    }

    /** The note-ons that sound, in the order the track holds them. */
    static List<Strike> strikes(Sequence sequence) {
        return pitchEvents(sequence).strikes();
    }

    static List<Bend> bends(Sequence sequence) {
        return pitchEvents(sequence).bends();
    }

    /** The tick of every note-off, in the order the track holds them. */
    static List<Long> releaseTicks(Sequence sequence) {
        var ticks = new ArrayList<Long>();

        for (var event : events(sequence)) {
            if (event.getMessage() instanceof ShortMessage message
                    && (message.getCommand() == ShortMessage.NOTE_OFF
                        || message.getCommand() == ShortMessage.NOTE_ON && !isSoundingNoteOn(message))) {
                ticks.add(event.getTick());
            }
        }

        return ticks;
    }

    static List<Expression> expressions(Sequence sequence) {
        var expressions = new ArrayList<Expression>();

        for (var event : events(sequence)) {
            if (event.getMessage() instanceof ShortMessage message && isController(message, ControlChange.EXPRESSION)) {
                expressions.add(new Expression(event.getTick(), message.getData2()));
            }
        }

        return expressions;
    }

    public static List<Mark> marks(Sequence sequence) {
        var marks = new ArrayList<Mark>();

        for (var event : events(sequence)) {
            if (event.getMessage() instanceof MetaMessage meta) {
                var location = ReachedElementMarker.from(meta);

                if (location != null) {
                    marks.add(new Mark(event.getTick(), location));
                }
            }
        }

        return marks;
    }

    private static List<MidiEvent> events(Sequence sequence) {
        var events = new ArrayList<MidiEvent>();

        for (var track : sequence.getTracks()) {
            for (var i = 0; i < track.size(); i++) {
                events.add(track.get(i));
            }
        }

        return events;
    }

    /** A note-on with no velocity is a note-off. */
    private static boolean isSoundingNoteOn(ShortMessage message) {
        return message.getCommand() == ShortMessage.NOTE_ON && message.getData2() > 0;
    }

    private static boolean isController(ShortMessage message, ControlChange controller) {
        return message.getCommand() == ShortMessage.CONTROL_CHANGE && message.getData1() == controller.number();
    }

    private static double semitonesOf(ShortMessage bend, int bendRange) {
        var value = bend.getData1() | (bend.getData2() << DATA_BITS);

        return (double) (value - PITCH_BEND_CENTER) / PITCH_BEND_CENTER * bendRange;
    }

    /** The MIDI tempo of every tempo event, in the order the track holds them. */
    static List<Integer> tempos(Sequence sequence) {
        var tempos = new ArrayList<Integer>();

        for (var event : events(sequence)) {
            if (event.getMessage() instanceof MetaMessage meta && isTempo(meta)) {
                tempos.add(microsecondsOf(meta));
            }
        }

        return tempos;
    }

    /** The MIDI tempo of the first tempo event. */
    public static int firstTempo(Sequence sequence) {
        return tempos(sequence).getFirst();
    }

    public static int programNumber(Sequence sequence) {
        return events(sequence).stream()
            .map(MidiEvent::getMessage)
            .filter(ShortMessage.class::isInstance)
            .map(ShortMessage.class::cast)
            .filter(message -> message.getCommand() == ShortMessage.PROGRAM_CHANGE)
            .findFirst()
            .orElseThrow()
            .getData1();
    }

    private static boolean isTempo(MetaMessage message) {
        return message.getType() == MidiMetaMessageTypes.SET_TEMPO;
    }

    private static int microsecondsOf(MetaMessage tempoMessage) {
        var microseconds = 0;

        for (var data : tempoMessage.getData()) {
            microseconds = (microseconds << BITS_PER_BYTE) | (data & BYTE_MASK);
        }

        return microseconds;
    }
}
