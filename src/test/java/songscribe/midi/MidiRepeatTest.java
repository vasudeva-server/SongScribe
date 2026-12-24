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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;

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
import static songscribe.midi.MidiLetters.letterOf;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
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
     */
    private record RepeatCase(
        String description,
        SongFactory.LineBuilder[] lines,
        String expectedOrder,
        PlaybackSettings settings,
        @Nullable ElementRange ending
    ) {

        /** A song with no ending, played with repeats taken. */
        RepeatCase(String description, SongFactory.LineBuilder[] lines, String expectedOrder) {
            this(description, lines, expectedOrder, REPEATED_PLAYBACK, null);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repeatCases")
    void testPlaybackFollowsTheRepeatMarkers(RepeatCase testCase) throws Exception {
        var song = song(testCase.lines(), testCase.ending());
        var sequence = playbackOf(song, testCase.settings());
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
                endingLines(), "AC", PLAIN_PLAYBACK, ENDING_OVER_B_AND_C)
        );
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
