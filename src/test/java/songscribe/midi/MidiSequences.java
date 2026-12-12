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

import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;

import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.Song;
import songscribe.ui.playback.MidiMetaMessageTypes;

/** Builds and reads a MIDI {@link Sequence} for a test. */
final class MidiSequences {

    private static final int PIANO = 0;
    private static final int FULL_PERCENT = 100;

    /** Every written note sounds for its full length, at the written tempo, without repeats. */
    static final PlaybackSettings PLAIN_PLAYBACK = new PlaybackSettings(
        PIANO, PlaybackTempo.PERCENT_100, FULL_PERCENT, false);

    /** Every written note sounds for its full length, at the written tempo, with repeats taken. */
    static final PlaybackSettings REPEATED_PLAYBACK = new PlaybackSettings(
        PIANO, PlaybackTempo.PERCENT_100, FULL_PERCENT, true);

    private MidiSequences() {}

    /**
     * The sequence {@code song} plays under {@code settings}, from its first note to its last.
     *
     * @param song     the song to play
     * @param settings how the playback sounds the notes
     * @return the whole sequence
     * @throws InvalidMidiDataException if the builder produces data a sequence cannot hold
     */
    static Sequence playbackOf(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
        return new MidiSequenceBuilder(song, settings).buildFullSequence();
    }

    /**
     * A sounding note and the MIDI tempo in force when it strikes.
     *
     * @param pitch                  the note's pitch
     * @param microsecondsPerQuarter the tempo of the last tempo event before the note's note-on
     */
    record NoteSpeed(int pitch, int microsecondsPerQuarter) {}

    private static final int BYTE_MASK = 0xFF;
    private static final int BITS_PER_BYTE = 8;

    private static final double MICROSECONDS_PER_MINUTE = 60_000_000.0;
    private static final double PERCENT_DIVISOR = 100.0;

    /**
     * The MIDI tempo of playing at {@code speed} under {@code playbackTempo}, from the MIDI
     * standard: the microseconds that one quarter note lasts at {@code speed} scaled by the
     * percentage.
     */
    static int expectedMicrosecondsPerQuarter(QuarterNotesPerMinute speed, PlaybackTempo playbackTempo) {
        var scaledSpeed = speed.value() * playbackTempo.percent() / PERCENT_DIVISOR;

        return (int) Math.round(MICROSECONDS_PER_MINUTE / scaledSpeed);
    }

    /**
     * Every sounding note of {@code sequence}, with the tempo in force at its note-on, in each
     * track's order. A tempo event that shares a tick with a note-on and comes before it in the
     * track is in force for that note.
     */
    static List<NoteSpeed> noteSpeeds(Sequence sequence) {
        var speeds = new ArrayList<NoteSpeed>();

        for (var track : sequence.getTracks()) {
            var microseconds = -1;

            for (var i = 0; i < track.size(); i++) {
                var message = track.get(i).getMessage();

                if (message instanceof MetaMessage meta && meta.getType() == MidiMetaMessageTypes.SET_TEMPO) {
                    microseconds = microsecondsOf(meta);
                } else if (message instanceof ShortMessage shortMessage
                        && shortMessage.getCommand() == ShortMessage.NOTE_ON && shortMessage.getData2() > 0) {
                    speeds.add(new NoteSpeed(shortMessage.getData1(), microseconds));
                }
            }
        }

        return speeds;
    }

    static int microsecondsOf(MetaMessage tempoMessage) {
        var microseconds = 0;

        for (var data : tempoMessage.getData()) {
            microseconds = (microseconds << BITS_PER_BYTE) | (data & BYTE_MASK);
        }

        return microseconds;
    }

    /**
     * The pitch of every note that sounds in {@code sequence}, track by track and in each track's
     * order. A note-on with no velocity is a note-off and is not a note that sounds.
     *
     * @param sequence the sequence to read
     * @return the pitch of each sounding note, in the order the tracks hold them
     */
    static List<Integer> noteOnPitches(Sequence sequence) {
        var pitches = new ArrayList<Integer>();

        for (var track : sequence.getTracks()) {
            for (var i = 0; i < track.size(); i++) {
                if (track.get(i).getMessage() instanceof ShortMessage message
                        && message.getCommand() == ShortMessage.NOTE_ON && message.getData2() > 0) {
                    pitches.add(message.getData1());
                }
            }
        }

        return pitches;
    }
}
