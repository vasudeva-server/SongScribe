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
import java.util.Objects;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.ArticulationType;
import songscribe.dom.BeatUnit;
import songscribe.dom.NoteElement;
import songscribe.dom.PlayOrder;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Stem;
import songscribe.midi.MidiSequences.Bend;
import songscribe.midi.MidiSequences.Expression;
import songscribe.midi.MidiSequences.Strike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.B_POSITION;
import static songscribe.midi.MidiLetters.C_POSITION;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.articulated;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.oneLineSong;
import static songscribe.midi.MidiLetters.sliding;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.bends;
import static songscribe.midi.MidiSequences.expressions;
import static songscribe.midi.MidiSequences.playbackOf;
import static songscribe.midi.MidiSequences.playing;
import static songscribe.midi.MidiSequences.releaseTicks;
import static songscribe.midi.MidiSequences.shareOf;
import static songscribe.midi.MidiSequences.strikes;
import static songscribe.midi.PlaybackChannel.NORMAL_EXPRESSION;

/**
 * {@link MidiSequenceBuilder#build}: the pitch of a glissando, a fall and a grace note with a
 * glissando, and the state of the channel after them.
 */
class MidiSlideTest extends UnitTest {

    private static final long QUARTER = BeatUnit.CROTCHET.ticks();

    /** How close a pitch bend comes to a whole number of semitones. */
    private static final double BEND_TOLERANCE = 0.01;

    private static final PlaybackSettings SHORT_NOTES = playing(PlaybackNoteDuration.PERCENT_32);
    private static final PlaybackSettings NORMAL_NOTES = playing(PlaybackNoteDuration.PERCENT_66);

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
            new Pair("falling", A_POSITION, C_POSITION),
            new Pair("rising", C_POSITION, A_POSITION));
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

    @ParameterizedTest(name = "staccato: {0}")
    @ValueSource(booleans = {false, true})
    void testAFallKeepsItsArticulationAndSlidesDownToItsRelease(boolean staccato) throws Exception {
        var song = oneLineSong(line -> {
            var falling = staccato
                ? articulated(note(A_POSITION), ArticulationType.STACCATO)
                : note(A_POSITION);
            line.append(sliding(falling, Slide.FALL));
            line.append(note(A_POSITION));
        });

        var sequence = playbackOf(song, NORMAL_NOTES);

        var release = releaseTicks(sequence).getFirst();
        var percent = staccato
            ? Objects.requireNonNull(ArticulationType.STACCATO.getMidiDurationPercent())
            : PlaybackNoteDuration.PERCENT_66.percent();
        assertThat(release).isEqualTo(shareOf(QUARTER, percent));

        var fallBends = bends(sequence).stream().filter(bend -> bend.tick() <= release).toList();
        assertThat(fallBends).extracting(Bend::semitones).isSortedAccordingTo((first, second) ->
            Double.compare(second, first));
        assertThat(fallBends.getLast().semitones()).isNegative();
        assertThat(strikes(sequence).getLast().bendSemitones()).isZero();
    }

    @Test
    void testTheNoteAfterAFallStrikesAtTheNormalExpression() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(note(A_POSITION), Slide.FALL));
            line.append(note(A_POSITION));
        });

        assertThat(strikes(playbackOf(song, NORMAL_NOTES))).extracting(Strike::expression)
            .containsExactly(NORMAL_EXPRESSION, NORMAL_EXPRESSION);
    }

    @Test
    void testASequenceThatEndsInASlideLeavesTheChannelUnbentAndAtTheExpressionItStartedWith() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(note(A_POSITION), Slide.FALL));
        });

        var sequence = playbackOf(song, NORMAL_NOTES);

        assertThat(expressions(sequence)).extracting(Expression::value)
            .anyMatch(value -> value < NORMAL_EXPRESSION)
            .startsWith(NORMAL_EXPRESSION)
            .endsWith(NORMAL_EXPRESSION);
        assertThat(bends(sequence).getLast().semitones()).isZero();
    }

    @Test
    void testTheSlideFromAGraceNoteEndsAtTheNormalExpression() throws Exception {
        var song = oneLineSong(line -> {
            line.append(sliding(graceQuaver(A_POSITION), Slide.GLISSANDO));
            line.append(note(C_POSITION));
        });

        var sequence = playbackOf(song, NORMAL_NOTES);

        assertThat(strikes(sequence).getFirst().expression()).isLessThan(NORMAL_EXPRESSION);
        assertThat(expressions(sequence).getLast().value()).isEqualTo(NORMAL_EXPRESSION);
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

    static Stream<PlaybackSettings> repeatSettings() {
        return Stream.of(PlayOrder.Repeats.values()).map(MidiSequences::playing);
    }

    @ParameterizedTest
    @MethodSource("repeatSettings")
    void testNoSlideFromAGraceNoteCrossesTheEndOfItsLine(PlaybackSettings settings) throws Exception {
        var song = song(new SongFactory.LineBuilder[] {
            lineWithoutAccidentals(line -> {
                line.append(note(C_POSITION));
                line.append(graceQuaver(A_POSITION));
            }),
            line -> line.append(note(C_POSITION))
        }, null);

        assertThat(bends(playbackOf(song, settings))).isEmpty();
    }

    /** The section starts inside its line, so the line rule does not cover the way back. */
    @Test
    void testNoSlideFromAGraceNoteGoesBackWithARepeat() throws Exception {
        var song = oneLineSong(line -> {
            line.append(note(B_POSITION));
            line.append(repeatLeft());
            line.append(note(C_POSITION));
            line.append(graceQuaver(A_POSITION));
            line.append(repeatRight());
        });

        assertThat(bends(playbackOf(song, REPEATED_PLAYBACK))).isEmpty();
    }

    private static int pitchAt(Song song, int elementIndex) {
        return ((NoteElement) song.getLine(FIRST_LINE).getElement(elementIndex)).getPitch();
    }
}
