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

package songscribe.dom;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.compactElement;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.songOfLines;

/**
 * Both ends of a {@link ProvisionalInsertion} leave the song as it was before the insertion:
 * {@link ProvisionalInsertion#abort} at once, and {@link ProvisionalInsertion#commit} once its
 * bracket is undone. That covers the accidental states the landing decided, and the lyric chain and
 * the glissando the landing broke. And before either end, a grace note answers whether it sounds
 * the pitch of the note after it, one already there or one still to land there. Until the commit,
 * the song misses the same syllables as before the insertion.
 */
class ProvisionalInsertionTest extends UnitTest {

    private static final int INSERTION_INDEX = 1;

    /** How the provisional insertion ends. */
    private enum Exit {
        ABORT {
            @Override
            void end(Song song, ProvisionalInsertion insertion, BatchRecorder recorder) {
                insertion.abort();

                assertThat(recorder.mutationLists()).as("an abort leaves no undo step").isEmpty();
            }
        },
        COMMIT_THEN_UNDO {
            @Override
            void end(Song song, ProvisionalInsertion insertion, BatchRecorder recorder) {
                song.withModification(insertion::commit);
                recorder.edits().getFirst().undo();
            }
        };

        abstract void end(Song song, ProvisionalInsertion insertion, BatchRecorder recorder);
    }

    private static final int GRACE_STAFF_POSITION = 3;

    private static final int OTHER_STAFF_POSITION = 4;

    private static final String SHARP_GRACE = "g" + GRACE_STAFF_POSITION + "s";

    /**
     * A grace note inserted provisionally into a one-line song in {@link Key#NO_ACCIDENTALS}, and
     * whether it sounds the pitch of the note after it.
     *
     * @param description the case, as the test's display name
     * @param notation    the line's compact notation before the grace note lands
     * @param graceToken  the compact token of the grace note
     * @param graceIndex  where the grace note lands
     * @param query       the question asked of the insertion
     * @param expected    the answer
     */
    private record PairingCase(
        String description,
        String notation,
        String graceToken,
        int graceIndex,
        Predicate<ProvisionalInsertion> query,
        boolean expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairingCases")
    void testAGraceNoteSoundsThePitchOfTheNoteAfterItAsTheChainWalkDecidesIt(PairingCase testCase) {
        var line = compactSong(Key.NO_ACCIDENTALS, testCase.notation()).getLine(0);
        var grace = (NoteElement) compactElement(testCase.graceToken());
        var insertion = line.insertProvisionally(testCase.graceIndex(), grace);

        assertThat(testCase.query().test(insertion)).isEqualTo(testCase.expected());
    }

    static Stream<PairingCase> pairingCases() {
        return Stream.of(
            new PairingCase("a grace note in front of a note on its pitch sounds it",
                String.valueOf(GRACE_STAFF_POSITION), "g" + GRACE_STAFF_POSITION, 0,
                ProvisionalInsertion::soundsPitchOfNextNote, true),
            new PairingCase("a grace note in front of a note on another pitch does not sound it",
                String.valueOf(OTHER_STAFF_POSITION), "g" + GRACE_STAFF_POSITION, 0,
                ProvisionalInsertion::soundsPitchOfNextNote, false),
            hostToInsert("a host to insert with the grace note's accidental",
                () -> StaffElementFactory.note(GRACE_STAFF_POSITION, Accidental.SHARP), true),
            hostToInsert("a host to insert with another accidental",
                () -> StaffElementFactory.note(GRACE_STAFF_POSITION, Accidental.NATURAL), false),
            hostToInsert("a bare host to insert adopts the grace note's accidental",
                () -> StaffElementFactory.note(GRACE_STAFF_POSITION), true),
            hostToInsert("a bare host to insert on another staff position",
                () -> StaffElementFactory.note(OTHER_STAFF_POSITION), false)
        );
    }

    /** A sharp grace note landed after a rest, asked about a host that would land after it. */
    private static PairingCase hostToInsert(String description, Supplier<NoteElement> host, boolean expected) {
        return new PairingCase(description, "R", SHARP_GRACE, 1,
            insertion -> insertion.soundsPitchOfHostToInsert(host.get()), expected);
    }

    /**
     * A song with no lyric, and where a grace note lands in its first line.
     *
     * @param description the case, as the test's display name
     * @param notations   the compact notation of each line before the grace note lands
     */
    private record WaitingCase(String description, List<String> notations) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WaitingCase> waitingCases() {
        return Stream.of(
            new WaitingCase("between two notes", List.of("3 3")),
            new WaitingCase("between two tied notes", List.of("3 ~ 3")),
            new WaitingCase("after a note tied to the first note of the next line", List.of("3 ~", "3")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("waitingCases")
    void testAWaitingNoteChangesNoMissingSyllableAndNoTie(WaitingCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, testCase.notations().toArray(String[]::new));
        var line = song.getLine(0);
        var anchor = line.noteAt(INSERTION_INDEX - 1);
        var wasTied = anchor.isTiedToNext();
        var missingBefore = elementsMissingASyllable(song);

        var insertion = line.insertProvisionally(INSERTION_INDEX, (NoteElement) compactElement("g4"));

        assertThat(elementsMissingASyllable(song)).as("while the note waits").isEqualTo(missingBefore);

        insertion.abort();

        assertThat(elementsMissingASyllable(song)).as("after the abort").isEqualTo(missingBefore);
        assertThat(anchor.isTiedToNext()).as("the tie after the abort").isEqualTo(wasTied);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("waitingCases")
    void testACommittedNoteMissesItsSyllable(WaitingCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, testCase.notations().toArray(String[]::new));
        var insertion = song.getLine(0).insertProvisionally(INSERTION_INDEX, (NoteElement) compactElement("g4"));

        song.withModification(insertion::commit);

        assertThat(elementsMissingASyllable(song)).contains(insertion.note());
    }

    private static List<StaffElement> elementsMissingASyllable(Song song) {
        return song.getLines().stream()
            .flatMap(line -> IntStream.range(0, line.elementCount())
                .filter(index -> line.isSyllableMissingAt(index, Script.LATIN))
                .mapToObj(line::getElement))
            .toList();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Exit.class)
    void testTheExitOfAProvisionalInsertionLeavesTheSongAsBeforeTheInsertion(Exit exit) {
        var melismaStart = withLyric((NoteElement) compactElement("3f"), Script.LATIN,
            new Lyric.Syllable(text("hal"), SyllableEnd.MELISMA));
        melismaStart.setSlide(Slide.GLISSANDO);
        var melismaCarrier = withLyric((NoteElement) compactElement("4"), Script.LATIN,
            new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA));
        var melismaStop = withLyric((NoteElement) compactElement("3"), Script.LATIN,
            new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
        var original = List.<StaffElement>of(melismaStart, melismaCarrier, melismaStop);
        var song = songOfLines(original);
        var line = song.getLine(0);
        var accidentalBefore = melismaStop.chainedAccidental();
        var recorder = new BatchRecorder(song);

        try {
            var insertion = line.insertProvisionally(INSERTION_INDEX, (NoteElement) compactElement("g3n"));

            assertThat(melismaStop.chainedAccidental())
                .as("the grace note's natural reaches the last note before the exit")
                .isNotEqualTo(accidentalBefore);

            exit.end(song, insertion, recorder);

            assertThat(line.getElements()).hasSameSizeAs(original)
                .zipSatisfy(original, (actual, expected) -> assertThat(actual).isSameAs(expected));
            assertThat(notation(line)).containsExactly("hal_", "~", "|");
            assertThat(melismaStart.getSlide()).isEqualTo(Slide.GLISSANDO);
            assertThat(melismaStop.chainedAccidental()).isEqualTo(accidentalBefore);
        } finally {
            recorder.dispose();
        }
    }
}
