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

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.dom.LineDraft;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.midi.MidiSequences.Strike;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.C_POSITION;
import static songscribe.midi.MidiLetters.ENDING_OVER_B_AND_C;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.playbackOf;
import static songscribe.midi.MidiSequences.playing;
import static songscribe.midi.MidiSequences.releaseTicks;
import static songscribe.midi.MidiSequences.shareOf;
import static songscribe.midi.MidiSequences.strikes;

/**
 * {@link MidiSequenceBuilder#build} plays a tie chain as one note, and releases a tied note that
 * playback leaves without reaching the note its tie leads to.
 */
class MidiTieTest extends UnitTest {

    private static final int PITCH = 3;

    /** The written notes of a tied pair, and of a chain with a middle note. */
    private static final int PAIR_NOTES = 2;
    private static final int CHAIN_NOTES = 3;

    private static final long QUARTER = BeatUnit.CROTCHET.ticks();
    private static final long END_OF_THIRD_NOTE = 3 * QUARTER;

    /** Shorter than the written length, so the release shows which notes of a chain are shortened. */
    private static final PlaybackNoteDuration CHAIN_NOTE_DURATION = PlaybackNoteDuration.PERCENT_66;

    /**
     * A tie chain, and how many written notes it joins.
     *
     * @param description  the case, as the test's display name
     * @param lines        the song's lines in compact notation, holding the chain and bars
     * @param writtenNotes the written notes the chain joins
     */
    private record ChainCase(String description, String[] lines, int writtenNotes) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testAChainStrikesOnceAndReleasesWhereItsLastNoteReleases(ChainCase testCase) throws Exception {
        var chain = playbackOf(compactSong(Key.NO_ACCIDENTALS, testCase.lines()), playing(CHAIN_NOTE_DURATION));

        var startOfLastNote = (testCase.writtenNotes() - 1) * QUARTER;
        assertThat(strikes(chain)).extracting(Strike::tick).containsExactly(0L);
        assertThat(releaseTicks(chain))
            .as("one release, after the last note of the chain sounds for its share, the earlier ones in full")
            .containsExactly(startOfLastNote + shareOf(QUARTER, CHAIN_NOTE_DURATION.percent()));
    }

    static Stream<ChainCase> chainCases() {
        return Stream.of(
            new ChainCase("a tied pair", new String[] {PITCH + " ~ " + PITCH}, PAIR_NOTES),
            new ChainCase("a tied pair across a barline", new String[] {PITCH + " ~ | " + PITCH}, PAIR_NOTES),
            new ChainCase("a tied pair across a line break", new String[] {PITCH + " ~", "" + PITCH}, PAIR_NOTES),
            new ChainCase("a chain of three",
                new String[] {PITCH + " ~ " + PITCH + " ~ " + PITCH}, CHAIN_NOTES),
            new ChainCase("a chain of three across a line break",
                new String[] {PITCH + " ~ " + PITCH + " ~", "" + PITCH}, CHAIN_NOTES)
        );
    }

    /**
     * A tie that the order of play parts.
     *
     * @param description the case, as the test's display name
     * @param line        the song's one line
     * @param ending      the range an ending covers, or {@code null}
     * @param settings    how the playback sounds the song
     * @param start       where playback starts
     * @param strikeTicks where notes strike
     * @param releaseTicks where notes release
     */
    private record PartedCase(
        String description,
        SongFactory.LineBuilder line,
        @Nullable ElementRange ending,
        PlaybackSettings settings,
        ElementLocation start,
        List<Long> strikeTicks,
        List<Long> releaseTicks
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("partedCases")
    void testATieThatTheOrderOfPlayPartsReleasesAndStrikesAgain(PartedCase testCase) throws Exception {
        var song = song(new SongFactory.LineBuilder[] {testCase.line()}, testCase.ending());

        var sequence = MidiSequenceBuilder.build(song, testCase.settings(), testCase.start());

        assertThat(strikes(sequence)).extracting(Strike::tick).containsExactlyElementsOf(testCase.strikeTicks());
        assertThat(releaseTicks(sequence)).containsExactlyElementsOf(testCase.releaseTicks());
    }

    private static void appendTied(LineDraft line) {
        var tied = note(A_POSITION);
        line.append(tied);
        line.line().addTie(tied);
    }

    static Stream<PartedCase> partedCases() {
        return Stream.of(
            new PartedCase("a repeat that goes back releases the tied note, and reaches its target later",
                lineWithoutAccidentals(line -> {
                    line.append(repeatLeft());
                    appendTied(line);
                    line.append(repeatRight());
                    line.append(note(A_POSITION));
                }),
                null, REPEATED_PLAYBACK, ElementLocation.SONG_START,
                List.of(0L, QUARTER), List.of(QUARTER, END_OF_THIRD_NOTE)),

            new PartedCase("a skipped first ending releases the note tied into it",
                lineWithoutAccidentals(line -> {
                    line.append(repeatLeft());
                    appendTied(line);
                    line.append(note(A_POSITION));
                    line.append(repeatRight());
                    line.append(note(C_POSITION));
                }),
                ENDING_OVER_B_AND_C, PLAIN_PLAYBACK, ElementLocation.SONG_START,
                List.of(0L, QUARTER), List.of(QUARTER, 2 * QUARTER)),

            new PartedCase("playback that starts on the note a tie leads to strikes it",
                lineWithoutAccidentals(line -> {
                    appendTied(line);
                    line.append(note(A_POSITION));
                }),
                null, PLAIN_PLAYBACK, new ElementLocation(FIRST_LINE, 1),
                List.of(0L), List.of(QUARTER))
        );
    }
}
