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

import java.util.stream.Stream;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.Tempo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.midi.MidiSequences.expectedMicrosecondsPerQuarter;
import static songscribe.midi.MidiSequences.microsecondsOf;

/**
 * {@link MidiEventFactory#addTempoEvent}: the event states the MIDI tempo of the speed scaled by
 * the playback tempo, and MIDI can state it for every speed a song may hold under every playback
 * tempo.
 */
class MidiEventFactoryTest extends UnitTest {

    private static final int TICK = 0;

    /**
     * @param speed         the speed the event states
     * @param playbackTempo the playback tempo that scales it
     */
    private record TempoCase(QuarterNotesPerMinute speed, PlaybackTempo playbackTempo) {

        @Override
        public String toString() {
            return speed.numerator() + "/" + speed.denominator() + " quarter notes per minute at " + playbackTempo.label();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tempoCases")
    void testTheEventStatesTheTempoOfTheScaledSpeed(TempoCase testCase) throws Exception {
        var track = new Sequence(Sequence.PPQ, MidiSequenceBuilder.PPQ).createTrack();

        MidiEventFactory.addTempoEvent(track, TICK, testCase.speed(), testCase.playbackTempo());

        var message = (MetaMessage) track.get(0).getMessage();
        assertThat(microsecondsOf(message))
            .isEqualTo(expectedMicrosecondsPerQuarter(testCase.speed(), testCase.playbackTempo()));
    }

    /** Both ends of the range a song may hold, and the song's default speed, under every playback tempo. */
    static Stream<TempoCase> tempoCases() {
        return Stream.of(
                QuarterNotesPerMinute.MIN, Tempo.DEFAULT.quarterNotesPerMinute(), QuarterNotesPerMinute.MAX)
            .flatMap(speed -> Stream.of(PlaybackTempo.values()).map(tempo -> new TempoCase(speed, tempo)));
    }
}
