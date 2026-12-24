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

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ArticulationType;
import songscribe.dom.BeatUnit;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.Stem;
import songscribe.midi.MidiSequences.Bend;
import songscribe.midi.MidiSequences.Expression;
import songscribe.midi.MidiSequences.Strike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.B_POSITION;
import static songscribe.midi.MidiLetters.C_POSITION;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.articulated;
import static songscribe.midi.MidiLetters.oneLineSong;
import static songscribe.midi.MidiLetters.sliding;
import static songscribe.midi.MidiSequences.bends;
import static songscribe.midi.MidiSequences.expressions;
import static songscribe.midi.MidiSequences.playbackOf;
import static songscribe.midi.MidiSequences.playing;
import static songscribe.midi.MidiSequences.releaseTicks;
import static songscribe.midi.MidiSequences.strikes;

/**
 * {@link MidiSequenceBuilder#build}: the pitch of a glissando, a fall and a grace note with a
 * glissando, and the state of the channel after them.
 */
class MidiSlideTest extends UnitTest {

    private static final long QUARTER = BeatUnit.CROTCHET.ticks();

    /** How close a pitch bend comes to a whole number of semitones. */
    private static final double BEND_TOLERANCE = 0.01;

    /** The largest value of a MIDI controller: full expression. */
    private static final int FULL_EXPRESSION = 127;

    private static final PlaybackSettings SHORT_NOTES = playing(PlaybackNoteDuration.PERCENT_32);
    private static final PlaybackSettings NORMAL_NOTES = playing(PlaybackNoteDuration.PERCENT_66);

    private static final long WHOLE_PERCENT = 100;

    private static final int GRACE_INDEX = 0;
    private static final int HOST_INDEX = 1;
    private static final int TARGET_INDEX = 2;

    /**
     * Two notes a glissando or a grace note joins.
     *
     * @param description  the case, as the test's display name
     * @param from         the staff position of the first note
     * @param to           the staff position of the second
     */
    private record Pair(String description, int from, int to) {}

    static Stream<Pair> pairs() {
        return Stream.of(
            new Pair("one direction", A_POSITION, C_POSITION),
            new Pair("the other direction", C_POSITION, A_POSITION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void testAGlissandoReleasesOneTickEarlyAndSlidesToThePitchOfItsTarget(Pair pair) throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(articulated(note(pair.from()), ArticulationType.STACCATO), Slide.GLISSANDO));
            line.append(note(pair.to()));
        });

        var sequence = playbackOf(song, SHORT_NOTES);

        var interval = pitchAt(song, 1) - pitchAt(song, 0);
        assertThat(releaseTicks(sequence).getFirst()).isEqualTo(QUARTER - 1);
        assertThat(bends(sequence))
            .filteredOn(bend -> bend.tick() <= QUARTER)
            .anySatisfy(bend -> assertThat(bend.semitones()).isCloseTo(interval, within(BEND_TOLERANCE)))
            .allSatisfy(bend -> assertThat(Math.abs(bend.semitones()))
                .isLessThanOrEqualTo(Math.abs(interval) + BEND_TOLERANCE));
        assertThat(strikes(sequence).getLast().bendSemitones()).isZero();
    }

    @Test
    void testAFallKeepsItsArticulationAndSlidesDownToItsRelease() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(note(A_POSITION), Slide.FALL));
            line.append(note(A_POSITION));
        });

        var sequence = playbackOf(song, NORMAL_NOTES);

        var release = releaseTicks(sequence).getFirst();
        var percent = PlaybackNoteDuration.PERCENT_66.percent();
        assertThat(release).isEqualTo(QUARTER * percent / WHOLE_PERCENT);

        var fallBends = bends(sequence).stream().filter(bend -> bend.tick() <= release).toList();
        assertThat(fallBends).extracting(Bend::semitones).isSortedAccordingTo((first, second) ->
            Double.compare(second, first));
        assertThat(fallBends.getLast().semitones()).isNegative();
        assertThat(strikes(sequence).getLast().bendSemitones()).isZero();
    }

    @Test
    void testASequenceThatEndsInASlideLeavesTheChannelUnbentAndAtFullExpression() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(note(A_POSITION), Slide.FALL));
        });

        var sequence = playbackOf(song, NORMAL_NOTES);

        assertThat(expressions(sequence)).extracting(Expression::value)
            .anyMatch(value -> value < FULL_EXPRESSION);
        assertThat(expressions(sequence).getLast().value()).isEqualTo(FULL_EXPRESSION);
        assertThat(bends(sequence).getLast().semitones()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void testAGraceNoteWithAGlissandoStartsItsHostAtItsPitchAndSofter(Pair pair) throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(graceQuaver(pair.from()), Slide.GLISSANDO));
            line.append(note(pair.to()));
        });
        var alone = oneLineSong(line -> line.append(note(pair.to())));

        var sequence = playbackOf(song, NORMAL_NOTES);

        var host = pitchAt(song, HOST_INDEX);
        assertThat(strikes(sequence)).extracting(Strike::pitch).containsExactly(host);
        var strike = strikes(sequence).getFirst();
        assertThat(strike.tick()).isZero();
        assertThat(strike.bendSemitones()).isCloseTo(pitchAt(song, GRACE_INDEX) - host, within(BEND_TOLERANCE));
        assertThat(bends(sequence).getLast().semitones()).isZero();
        assertThat(strike.velocity()).isLessThan(strikes(playbackOf(alone, NORMAL_NOTES)).getFirst().velocity());
    }

    /**
     * A semiquaver's glissando starts before the longest slide from a grace note ends, so the two
     * would write bends over the same ticks.
     */
    @Test
    void testTheSlideFromAGraceNoteEndsBeforeTheSlideThatEndsItsHostStarts() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(graceQuaver(C_POSITION), Slide.GLISSANDO));
            line.append(sliding(semiquaver(B_POSITION, Stem.AUTO), Slide.GLISSANDO));
            line.append(note(A_POSITION));
        });
        var rising = pitchAt(song, GRACE_INDEX) < pitchAt(song, HOST_INDEX);
        assertThat(rising).as("the three pitches lie on one side of each other").isEqualTo(
            pitchAt(song, HOST_INDEX) < pitchAt(song, TARGET_INDEX));

        var sequence = playbackOf(song, NORMAL_NOTES);

        var nextStrike = strikes(sequence).getLast().tick();
        List<Double> hostBends = bends(sequence).stream()
            .filter(bend -> bend.tick() < nextStrike)
            .map(bend -> rising ? bend.semitones() : -bend.semitones())
            .toList();
        assertThat(hostBends).isSorted();
        assertThat(hostBends.getFirst()).isNegative();
        assertThat(hostBends.getLast()).isPositive();
    }

    private static int pitchAt(Song song, int elementIndex) {
        return ((NoteElement) song.getLine(FIRST_LINE).getElement(elementIndex)).getPitch();
    }
}
