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
import javax.sound.midi.InvalidMidiDataException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ArticulationType;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.SongFactory;
import songscribe.midi.MidiSequences.Strike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.articulated;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.marked;
import static songscribe.midi.MidiLetters.oneLineSong;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.strikes;

/**
 * {@link VelocityMap#from}, as {@link MidiSequenceBuilder} strikes notes with it: the dynamic in
 * force in score order, and the accent.
 */
class MidiVelocityTest extends UnitTest {

    /**
     * @param description the case, as the test's display name
     * @param lines       the song's lines
     * @param settings    how the playback sounds the song
     * @param start       where playback starts
     * @param expected    the dynamic under which each note that sounds strikes, in order
     */
    private record DynamicCase(
        String description,
        SongFactory.LineBuilder[] lines,
        PlaybackSettings settings,
        ElementLocation start,
        List<DynamicType> expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("dynamicCases")
    void testEachNoteStrikesUnderTheDynamicInForceAtItsLocation(DynamicCase testCase) throws Exception {
        var song = song(testCase.lines(), null);

        var sequence = MidiSequenceBuilder.build(song, testCase.settings(), testCase.start());

        var expected = testCase.expected().stream()
            .map(dynamic -> velocityOfOneNote(under(note(A_POSITION), dynamic)))
            .toList();
        assertThat(strikes(sequence)).extracting(Strike::velocity).containsExactlyElementsOf(expected);
    }

    static Stream<DynamicCase> dynamicCases() {
        var mezzoForte = DynamicType.MEZZO_FORTE;
        var piano = DynamicType.PIANO;
        var forte = DynamicType.FORTE;

        return Stream.of(
            new DynamicCase("a note before any dynamic strikes mezzo-forte",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(under(note(A_POSITION), forte));
                        line.append(note(A_POSITION));
                    })
                },
                PLAIN_PLAYBACK, ElementLocation.SONG_START, List.of(mezzoForte, forte, forte)),

            new DynamicCase("a dynamic holds over the lines after it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> line.append(under(note(A_POSITION), piano))),
                    lineWithoutAccidentals(line -> line.append(note(A_POSITION)))
                },
                PLAIN_PLAYBACK, ElementLocation.SONG_START, List.of(piano, piano)),

            new DynamicCase("a repeat jumping back does not carry a later dynamic with it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        line.append(note(A_POSITION));
                        line.append(under(note(A_POSITION), forte));
                        line.append(repeatRight());
                    })
                },
                REPEATED_PLAYBACK, ElementLocation.SONG_START,
                List.of(mezzoForte, forte, mezzoForte, forte)),

            new DynamicCase("playback from a note keeps the dynamic written before it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(under(note(A_POSITION), piano));
                        line.append(note(A_POSITION));
                    })
                },
                PLAIN_PLAYBACK, new ElementLocation(FIRST_LINE, 1), List.of(piano))
        );
    }

    @ParameterizedTest
    @EnumSource(DynamicType.class)
    void testANoteStrikesWithTheShareOfTheMaximumThatItsDynamicStates(DynamicType dynamic) {
        var velocity = velocityOfOneNote(under(note(A_POSITION), dynamic));

        var oneVelocityStep = 1.0 / Velocity.MAX;
        assertThat((double) velocity / Velocity.MAX)
            .isCloseTo(dynamic.getVelocityFraction(), within(oneVelocityStep));
    }

    @ParameterizedTest
    @EnumSource(DynamicType.class)
    void testAnAccentStrikesHarderThanItsDynamicUpToTheMaximum(DynamicType dynamic) {
        var plain = velocityOfOneNote(under(note(A_POSITION), dynamic));

        var accented = velocityOfOneNote(
            articulated(under(note(A_POSITION), dynamic), ArticulationType.ACCENT));

        if (plain == Velocity.MAX) {
            assertThat(accented).isEqualTo(Velocity.MAX);
        } else {
            assertThat(accented).isGreaterThan(plain).isLessThanOrEqualTo(Velocity.MAX);
        }
    }

    private static NoteElement under(NoteElement note, DynamicType dynamic) {
        return marked(note, new DynamicAttachment(dynamic));
    }

    private static int velocityOfOneNote(NoteElement note) {
        var song = oneLineSong(line -> line.append(note));

        try {
            return strikes(MidiSequences.playbackOf(song, PLAIN_PLAYBACK)).getFirst().velocity();
        } catch (InvalidMidiDataException invalid) {
            throw new AssertionError(invalid);
        }
    }
}
