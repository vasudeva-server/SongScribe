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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;

/**
 * Where a chain goes from one line to the next, what a melisma does at a paired grace note, what
 * deleting a lyric leaves, and what the lyric editor's edits leave. This is a corpus test of the
 * rules in {@code guides/subsystems/lyrics.md} on line breaks, repeats, paired grace notes,
 * extending a melisma, removing a melisma's carriers with its deleted syllable, the lyric editor's
 * cleared hyphens and carriers, and a commit that leaves the lyric as it was.
 */
class LyricChainTest extends UnitTest {

    private static final String SYLLABLE = "la";

    /**
     * A walk from one element of a song, and where it must land.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param from        where the walk starts
     * @param expected    where it lands, or {@code null} when it lands nowhere
     */
    private record WalkCase(
        String description, List<List<StaffElement>> lines, SongPlace from, @Nullable SongPlace expected
    ) {

        @Override
        public String toString() {
            return description;
        }

        @Nullable LyricPosition<Line> walk(Song song, Walk walk) {
            return walk.from(song.getLine(from.lineIndex()).lyricChain(Song.Script.LATIN), from.in(song));
        }
    }

    @FunctionalInterface
    private interface Walk {
        @Nullable LyricPosition<Line> from(LyricChain<Line> chain, LyricPosition<Line> start);
    }

    private static final int SECOND_LINE = 1;

    private static final SongPlace LAST_OF_ONE_NOTE_LINE = new SongPlace(0, 0);

    static Stream<WalkCase> coveringOpenerCases() {
        return Stream.of(
            new WalkCase("a carrier on the next line is covered by the syllable that opened the melisma",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END))),
                new SongPlace(SECOND_LINE, 1), LAST_OF_ONE_NOTE_LINE),
            new WalkCase("a note after the carrier that closes the melisma is covered by none",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA_END), crotchet())),
                new SongPlace(SECOND_LINE, 1), null),
            new WalkCase("a note after a repeat opening the next line is covered by none",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
                    List.of(repeatLeft(), crotchet())),
                new SongPlace(SECOND_LINE, 1), null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("coveringOpenerCases")
    void testTheOpenerOfASpanOnAnEarlierLineCoversTheNotesItReaches(WalkCase testCase) {
        assertLandsWhereExpected(testCase, LyricChainTest::openerOfCoveringSpan);
    }

    private static final SongPlace FIRST_OF_SECOND_LINE = new SongPlace(SECOND_LINE, 0);

    private static final SongPlace FIRST_NOTE = new SongPlace(0, 0);

    private static final SongPlace SECOND_NOTE = new SongPlace(0, 1);

    private static final SongPlace THIRD_NOTE = new SongPlace(0, 2);

    private static final Lyric MELISMA_START =
        new Lyric.Syllable(Song.Script.LATIN, text(SYLLABLE), SyllableEnd.MELISMA);

    /**
     * A melisma run on from one note, and every line's lyrics afterwards, in the notation of
     * {@link LyricNotes#notation(Song)}.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param from        the note the melisma runs on from
     * @param expected    each line's lyrics afterwards
     */
    private record StretchCase(
        String description, List<List<StaffElement>> lines, SongPlace from, List<List<String>> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StretchCase> forwardStretchCases() {
        return Stream.of(
            new StretchCase("a melisma from a paired grace note stops on its host",
                List.of(List.of(pairedGrace(MELISMA_START), crotchet(), crotchet())),
                FIRST_NOTE, List.of(List.of("la_", "|", ""))),
            new StretchCase("a melisma that reaches an empty paired grace note runs over it and stops on its host",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA), pairedGrace(null), crotchet(), crotchet())),
                FIRST_NOTE, List.of(List.of("la_", "~", "|", ""))),
            new StretchCase("a melisma from a line's last note closes on the next line",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)), List.of(crotchet())),
                FIRST_NOTE, List.of(List.of("la_"), List.of("|")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forwardStretchCases")
    void testAMelismaRunOnStopsOnTheNextNoteThatCanTakeASyllableNeverOnAPairedGraceNote(StretchCase testCase) {
        var song = songOfLines(testCase.lines());
        var chain = song.getLine(testCase.from().lineIndex()).lyricChain(Song.Script.LATIN);
        var stretch = chain.forwardStretch(testCase.from().in(song));

        assertThat(stretch).isNotNull();

        song.withModification(() -> chain.markMelismaCarrierRun(stretch));

        assertThat(notation(song)).isEqualTo(testCase.expected());
    }

    @Test
    void testAMelismaRunOnReachesTheSyllableOfAPairedGraceNoteItWouldReplace() {
        var graceSyllable = new Lyric.Syllable(Song.Script.LATIN, text(SYLLABLE), SyllableEnd.WORD_END);
        var song = songOfLines(List.of(
            syllable(SYLLABLE, SyllableEnd.WORD_END), pairedGrace(graceSyllable), crotchet(), crotchet()));
        var stretch = song.getLine(0).lyricChain(Song.Script.LATIN).forwardStretch(FIRST_NOTE.in(song));

        assertThat(stretch).isNotNull();
        assertThat(stretch.reached()).isEqualTo(SECOND_NOTE.in(song));
    }

    /**
     * A melisma extended back from one note, and every line's lyrics afterwards, in the notation of
     * {@link LyricNotes#notation(Song)}.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param from        the place the melisma extends back from
     * @param expected    each line's lyrics afterwards
     */
    private record BackwardCase(
        String description, List<List<StaffElement>> lines, SongPlace from, List<List<String>> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<BackwardCase> backwardCases() {
        return Stream.of(
            new BackwardCase("a syllable that continued its word ends the word and opens the melisma",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.CONTINUES)), List.of(crotchet())),
                FIRST_OF_SECOND_LINE, List.of(List.of("la_"), List.of("|"))),
            new BackwardCase("a melisma extended back from inside a word opens on the word's syllable",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN), crotchet())),
                THIRD_NOTE, List.of(List.of("la_", "~", "|"))),
            new BackwardCase("a carrier that closed a melisma continues it",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END)),
                    List.of(crotchet())),
                FIRST_OF_SECOND_LINE, List.of(List.of("la_", "~"), List.of("|"))),
            new BackwardCase("a melisma extended back onto a paired grace note stops on its host",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), pairedGrace(null), crotchet())),
                SECOND_NOTE, List.of(List.of("la_", "~", "|"))),
            new BackwardCase("a melisma extended back from an empty note it already ran over stops there",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    crotchet(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet())),
                THIRD_NOTE, List.of(List.of("la_", "~", "|", "", "")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("backwardCases")
    void testAMelismaExtendedBackRunsFromTheLyricBeforeAndStopsOnAnEditableNote(BackwardCase testCase) {
        var song = songOfLines(testCase.lines());
        var chain = song.getLine(testCase.from().lineIndex()).lyricChain(Song.Script.LATIN);
        var stretch = chain.backwardStretch(testCase.from().in(song));

        assertThat(stretch).isNotNull();

        song.withModification(() -> chain.buildBackwardChain(stretch));

        assertThat(notation(song)).isEqualTo(testCase.expected());
    }

    private static final int GRACE_NOTE = 0;

    private static final int FIRST_OF_WORD = 0;

    private static final int MIDDLE_OF_WORD = 1;

    private static final int LAST_OF_WORD = 2;

    /**
     * A lyric deleted from a one-line song, and the line's lyrics afterwards, in the notation of
     * {@link LyricNotes#notation(Line)}.
     *
     * @param description the case, as the test's display name
     * @param elements    the line's elements, in order
     * @param index       the element whose lyric is deleted
     * @param expected    the line's lyrics afterwards
     */
    private record DeleteCase(
        String description, List<StaffElement> elements, int index, List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DeleteCase> deleteCases() {
        return Stream.of(
            new DeleteCase("deleting a syllable that starts a melisma removes its carriers",
                List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet()),
                0, List.of("", "", "", "")),
            new DeleteCase("deleting a syllable that starts a melisma removes its carriers past a rest inside it",
                List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    crotchetRest(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet()),
                0, List.of("", "", "", "", "")),
            new DeleteCase("deleting a paired grace note's word-final syllable removes the carrier on its host",
                List.of(pairedGrace(MELISMA_START), carrier(Lyric.Carrier.Kind.MELISMA_END), crotchet()),
                GRACE_NOTE, List.of("", "", "")),
            new DeleteCase("deleting a syllable in the middle of a word leaves its word's carrier in its place",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    syllable("le", SyllableEnd.CONTINUES),
                    syllable("lu", SyllableEnd.WORD_END)),
                MIDDLE_OF_WORD, List.of("hal-", "-", "lu")),
            new DeleteCase("deleting a middle syllable gives the carriers after it the kind of the word before it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    syllable("le", SyllableEnd.CONTINUES_COMPOUND),
                    carrier(Lyric.Carrier.Kind.COMPOUND),
                    syllable("lu", SyllableEnd.WORD_END)),
                MIDDLE_OF_WORD, List.of("hal-", "-", "-", "lu")),
            new DeleteCase("deleting the first syllable of a word removes the carriers after it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END)),
                FIRST_OF_WORD, List.of("", "", "lu")),
            new DeleteCase("deleting the last syllable of a word ends the word on the syllable before it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END),
                    syllable("ja", SyllableEnd.WORD_END)),
                LAST_OF_WORD, List.of("hal", "", "", "ja")),
            new DeleteCase("deleting a word's carrier ends the word on the syllable before it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END)),
                MIDDLE_OF_WORD, List.of("hal", "", "lu"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deleteCases")
    void testDeletingALyricRepairsTheMelismaAndTheWordAroundIt(DeleteCase testCase) {
        var song = songOfLines(List.of(testCase.elements()));
        var line = song.getLine(0);

        song.withModification(() -> line.lyricChain(Song.Script.LATIN).deleteLyric(testCase.index()));

        assertThat(notation(line)).isEqualTo(testCase.expected());
    }

    private static final int FIRST_CARRIER = 1;

    private static final int SECOND_CARRIER = 2;

    /** What the lyric editor does to the chain of a one-line song, inside a bracket the test opens. */
    @FunctionalInterface
    private interface EditorStep {
        void apply(LyricChain<Line> chain);
    }

    /**
     * A chain the lyric editor breaks, and the line's lyrics afterwards, in the notation of
     * {@link LyricNotes#notation(Line)}.
     *
     * @param description the case, as the test's display name
     * @param elements    the line's elements, in order
     * @param step        what the editor does
     * @param expected    the line's lyrics afterwards
     */
    private record EditorBreakCase(
        String description, List<StaffElement> elements, EditorStep step, List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A melisma on four notes: its syllable, two carriers that continue it, and its stop. */
    private static List<StaffElement> fourNoteMelisma() {
        return List.of(
            syllable(SYLLABLE, SyllableEnd.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END));
    }

    static Stream<EditorBreakCase> editorBreakCases() {
        return Stream.of(
            new EditorBreakCase("clearing a word's carrier ends the word on the syllable before it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("le", SyllableEnd.WORD_END)),
                LyricChainTest::clearHyphenInMiddleOfWord, List.of("hal", "", "le")),
            new EditorBreakCase("a lone hyphen on an empty note after a continuing syllable gives it the word's carrier",
                List.of(syllable("hal", SyllableEnd.CONTINUES_COMPOUND), crotchet()),
                chain -> chain.continueWordOnto(MIDDLE_OF_WORD), List.of("hal--", "--")),
            new EditorBreakCase("a word-final syllable typed over a word's carrier removes the carriers after it",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END)),
                chain -> chain.write(MIDDLE_OF_WORD, LyricWrite.syllable("le", SyllableEnd.WORD_END)),
                List.of("hal-", "le", "", "lu")),
            new EditorBreakCase("a compound syllable typed over a word's carrier gives the carriers after it its kind",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END)),
                chain -> chain.write(MIDDLE_OF_WORD, LyricWrite.syllable("le", SyllableEnd.CONTINUES_COMPOUND)),
                List.of("hal-", "le--", "--", "lu")),
            new EditorBreakCase("an empty note left after a continuing syllable takes the word's carrier up to its next syllable",
                List.of(syllable("hal", SyllableEnd.CONTINUES), crotchet(), crotchet(), syllable("lu", SyllableEnd.WORD_END)),
                chain -> chain.adjustNeighborsForLyricDeletion(MIDDLE_OF_WORD), List.of("hal-", "-", "-", "lu")),
            new EditorBreakCase("an empty note left after a continuing syllable with no syllable after it ends the word",
                List.of(syllable("hal", SyllableEnd.CONTINUES), crotchet()),
                chain -> chain.adjustNeighborsForLyricDeletion(MIDDLE_OF_WORD), List.of("hal", "")),
            new EditorBreakCase("clearing a carrier ends the melisma on the carrier before it and removes the carriers after it",
                fourNoteMelisma(), chain -> chain.breakMelismaChain(SECOND_CARRIER), List.of("la_", "|", "", "")),
            new EditorBreakCase("clearing a melisma's first carrier ends the melisma on its syllable and removes the carriers after it",
                fourNoteMelisma(), chain -> chain.breakMelismaChain(FIRST_CARRIER), List.of("la", "", "", "")),
            new EditorBreakCase("typing a syllable over a carrier ends the melisma on the carrier before it",
                fourNoteMelisma(),
                chain -> {
                    chain.breakChainAt(SECOND_CARRIER);
                    chain.write(SECOND_CARRIER, LyricWrite.syllable("ta", SyllableEnd.WORD_END));
                },
                List.of("la_", "|", "ta", ""))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("editorBreakCases")
    void testAChainTheLyricEditorBreaksEndsOnTheLyricBefore(EditorBreakCase testCase) {
        var song = songOfLines(List.of(testCase.elements()));
        var line = song.getLine(0);

        song.withModification(() -> testCase.step().apply(line.lyricChain(Song.Script.LATIN)));

        assertThat(notation(line)).isEqualTo(testCase.expected());
    }

    @Test
    void testAWriteOfTheLyricAlreadyStoredRecordsNoChange() {
        var song = songOfLines(List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END))));
        var chain = song.getLine(0).lyricChain(Song.Script.LATIN);
        var recorder = new BatchReplay.BatchRecorder();

        try {
            song.withModification(() -> chain.write(0, LyricWrite.syllable(SYLLABLE, SyllableEnd.WORD_END)));

            assertThat(recorder.batches()).allMatch(List::isEmpty);
        } finally {
            recorder.dispose();
        }
    }

    private static void clearHyphenInMiddleOfWord(LyricChain<Line> chain) {
        var predecessor = chain.hyphenChainPredecessor(MIDDLE_OF_WORD);

        assertThat(predecessor).isNotNull();

        chain.breakHyphenChain(predecessor);
    }

    private static @Nullable LyricPosition<Line> openerOfCoveringSpan(
        LyricChain<Line> chain, LyricPosition<Line> position
    ) {
        var span = chain.coveringLyricSpan(position);

        return span == null ? null : span.opener();
    }

    private static void assertLandsWhereExpected(WalkCase testCase, Walk walk) {
        var song = songOfLines(testCase.lines());
        var expected = testCase.expected();

        assertThat(testCase.walk(song, walk)).isEqualTo(expected == null ? null : expected.in(song));
    }
}
