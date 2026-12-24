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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementLocation;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.midi.MidiSequences.Mark;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatLeftRight;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.B_POSITION;
import static songscribe.midi.MidiLetters.C_POSITION;
import static songscribe.midi.MidiLetters.ENDING_OVER_B_AND_C;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.letterOf;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.marks;
import static songscribe.midi.MidiSequences.noteOnPitches;
import static songscribe.midi.MidiSequences.playbackOf;

/**
 * {@link songscribe.dom.PlayOrder}, as {@link MidiSequenceBuilder} plays it: a {@code :|} or {@code :|:} replays the
 * section {@link songscribe.dom.RepeatSections#sectionStart} names once, then plays on; a
 * {@code :|} with no open section is an unbalanced repeat, which the linter reports, and playback
 * plays past it without a replay; a jump to an earlier line continues on that line. With repeats
 * taken the replay skips a first ending for the second; with repeats off the first ending is
 * skipped and the section plays once.
 */
class MidiRepeatTest extends UnitTest {

    /** The B of {@code |: A B :|}, which is also the first note of the first ending. */
    private static final int B_INDEX_IN_SECTION = 2;

    /** The elements of {@code |: A :| B}. */
    private static final int OPENER_INDEX = 0;
    private static final int A_INDEX = 1;
    private static final int CLOSER_INDEX = 2;
    private static final int B_INDEX = 3;

    /**
     * A song built from one {@link SongFactory.LineBuilder} per line, and the order its notes
     * must sound in.
     *
     * @param description   the case, as the test's display name
     * @param lines         the song's lines, in song order
     * @param expectedOrder the letters of {@link MidiLetters}, in the order their note-ons must
     *                      appear
     * @param settings      how the playback sounds the song, repeats taken or not
     * @param ending        the range of the first line's elements an ending covers, or
     *                      {@code null} when the song has none
     * @param startIndex    the element of the first line where playback starts
     */
    private record RepeatCase(
        String description,
        SongFactory.LineBuilder[] lines,
        String expectedOrder,
        PlaybackSettings settings,
        @Nullable ElementRange ending,
        int startIndex
    ) {

        /** A song with no ending, played whole with repeats taken. */
        RepeatCase(String description, SongFactory.LineBuilder[] lines, String expectedOrder) {
            this(description, lines, expectedOrder, REPEATED_PLAYBACK, null, 0);
        }

        /** A whole song with an ending. */
        RepeatCase(
            String description,
            SongFactory.LineBuilder[] lines,
            String expectedOrder,
            PlaybackSettings settings,
            ElementRange ending
        ) {
            this(description, lines, expectedOrder, settings, ending, 0);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repeatCases")
    void testPlaybackFollowsTheRepeatMarkers(RepeatCase testCase) throws Exception {
        var song = song(testCase.lines(), testCase.ending());
        var start = new ElementLocation(FIRST_LINE, testCase.startIndex());
        var sequence = MidiSequenceBuilder.build(song, testCase.settings(), start);
        var order = new StringBuilder();

        noteOnPitches(sequence).forEach(pitch -> order.append(letterOf(pitch)));

        assertThat(order.toString()).isEqualTo(testCase.expectedOrder());
    }

    static Stream<RepeatCase> repeatCases() {
        return Stream.of(
            new RepeatCase("|: A :| B plays A A B",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                        line.append(repeatRight());
                        line.append(note(B_POSITION));
                    })
                },
                "AAB"),

            new RepeatCase("A :| B plays A A B",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(repeatRight());
                        line.append(note(B_POSITION));
                    })
                },
                "AAB"),

            new RepeatCase("A :| B :| plays A A B, the second :| having no open section",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(repeatRight());
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                    })
                },
                "AAB"),

            new RepeatCase("A || B :| plays A B, the || having closed the section before the :|",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(doubleBarline());
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                    })
                },
                "AB"),

            new RepeatCase("|: A :|: B :| C plays A A B B C",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                        line.append(repeatLeftRight());
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                        line.append(note(C_POSITION));
                    })
                },
                "AABBC"),

            new RepeatCase("|: A on one line, B :| C on the next, plays A B A B C",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                    }),
                    line -> {
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                        line.append(note(C_POSITION));
                    }
                },
                "ABABC"),

            new RepeatCase("|: A [B :| [C with repeats taken plays A B A C, the first ending skipped on the replay",
                endingLines(), "ABAC", REPEATED_PLAYBACK, ENDING_OVER_B_AND_C),

            new RepeatCase("|: A [B :| [C with repeats off plays A C, the first ending skipped",
                endingLines(), "AC", PLAIN_PLAYBACK, ENDING_OVER_B_AND_C),

            new RepeatCase("|: A |: B :| C :| goes back once for each :|, the inner one to the inner |:",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                        line.append(repeatLeft());
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                        line.append(note(C_POSITION));
                        line.append(repeatRight());
                    })
                },
                "ABBCABC"),

            new RepeatCase("playback from B inside |: A B :| C still goes back to the start of the section",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                        line.append(note(B_POSITION));
                        line.append(repeatRight());
                        line.append(note(C_POSITION));
                    })
                },
                "BABC", REPEATED_PLAYBACK, null, B_INDEX_IN_SECTION),

            new RepeatCase("playback from inside a first ending plays it, then skips it on the replay",
                endingLines(), "BAC", REPEATED_PLAYBACK, ENDING_OVER_B_AND_C, B_INDEX_IN_SECTION),

            new RepeatCase("with repeats off, playback from inside a first ending goes to the second",
                endingLines(), "C", PLAIN_PLAYBACK, ENDING_OVER_B_AND_C, B_INDEX_IN_SECTION)
        );
    }

    /**
     * Each element that sounds or is passed is marked at the tick where playback reaches it. The
     * terminal that the song maintains is not marked, and a {@code :|} that goes back is passed
     * only when it does not.
     */
    @Test
    void testTheSequenceMarksEachStepAtTheTickWherePlaybackReachesIt() throws Exception {
        var song = song(new SongFactory.LineBuilder[] {
            lineWithoutAccidentals(line -> {
                line.append(repeatLeft());
                line.append(note(A_POSITION));
                line.append(repeatRight());
                line.append(note(B_POSITION));
            })
        }, null);
        var quarter = BeatUnit.CROTCHET.ticks();

        var sequence = playbackOf(song, REPEATED_PLAYBACK);

        assertThat(marks(sequence)).containsExactly(
            markAt(0, OPENER_INDEX),
            markAt(0, A_INDEX),
            markAt(quarter, A_INDEX),
            markAt(2L * quarter, CLOSER_INDEX),
            markAt(2L * quarter, B_INDEX));
    }

    private static Mark markAt(long tick, int elementIndex) {
        return new Mark(tick, new PlayingNoteMarker(FIRST_LINE, elementIndex));
    }

    /**
     * {@code |: A B :| C}: a repeated section whose closing {@code :|} is the split of the ending
     * {@link MidiLetters#ENDING_OVER_B_AND_C} covers, B being the first bracket and C the second.
     */
    private static SongFactory.LineBuilder[] endingLines() {
        return new SongFactory.LineBuilder[] {
            lineWithoutAccidentals(line -> {
                line.append(repeatLeft());
                line.append(note(A_POSITION));
                line.append(note(B_POSITION));
                line.append(repeatRight());
                line.append(note(C_POSITION));
            })
        };
    }
}
