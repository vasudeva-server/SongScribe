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
import java.util.concurrent.atomic.AtomicReference;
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
 * Which span covers a note on a later line, and what each edit that {@link LyricChain#commit}
 * makes leaves, or whether it refuses the edit.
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

    private static final SongPlace FOURTH_NOTE = new SongPlace(0, 3);

    private static final Lyric MELISMA_START =
        new Lyric.Syllable(text(SYLLABLE), SyllableEnd.MELISMA);

    private static final LyricEdit ERASE = new LyricEdit.Write(new LyricWrite.Erase());

    private static final LyricEdit RUN_MELISMA_ON = new LyricEdit.RunMelismaOn(text("ta"));

    private static final LyricEdit EXTEND_MELISMA_BACK = new LyricEdit.ExtendMelismaBack();

    private static final LyricEdit CONTINUE_WORD = new LyricEdit.ContinueWord();

    /**
     * An edit that {@link LyricChain#commit} makes, and every line's lyrics afterwards, in the
     * notation of {@link LyricNotes#notation(Song)}.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param at          the element edited
     * @param edit        the edit
     * @param returned    where the commit says the edit's lyric ends
     * @param expected    each line's lyrics afterwards
     */
    private record CommitCase(
        String description, List<List<StaffElement>> lines, SongPlace at, LyricEdit edit, SongPlace returned,
        List<List<String>> expected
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

    private static LyricEdit wordFinal(String text) {
        return new LyricEdit.Write(LyricWrite.syllable(text, SyllableEnd.WORD_END));
    }

    static Stream<CommitCase> commitCases() {
        return Stream.of(
            new CommitCase("a word-final syllable typed over a word's carrier removes the carriers after it",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, wordFinal("le"), SECOND_NOTE, List.of(List.of("hal-", "le", "", "lu"))),
            new CommitCase("a compound syllable typed over a word's carrier gives the carriers after it its kind",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, new LyricEdit.Write(LyricWrite.syllable("le", SyllableEnd.CONTINUES_COMPOUND)),
                SECOND_NOTE, List.of(List.of("hal-", "le--", "--", "lu"))),
            new CommitCase("a syllable typed over a carrier ends the melisma on the carrier before it and removes the carriers after it",
                List.of(fourNoteMelisma()), THIRD_NOTE, wordFinal("ta"), THIRD_NOTE,
                List.of(List.of("la_", "|", "ta", ""))),
            new CommitCase("a syllable typed over a melisma's first carrier ends the melisma on its syllable",
                List.of(fourNoteMelisma()), SECOND_NOTE, wordFinal("ta"), SECOND_NOTE,
                List.of(List.of("la", "ta", "", ""))),
            new CommitCase("a syllable typed over the carrier that stops a melisma ends it on the carrier before it",
                List.of(fourNoteMelisma()), FOURTH_NOTE, wordFinal("ta"), FOURTH_NOTE,
                List.of(List.of("la_", "~", "|", "ta"))),
            new CommitCase("erasing a carrier ends the melisma on the carrier before it and removes the carriers after it",
                List.of(fourNoteMelisma()), THIRD_NOTE, ERASE, THIRD_NOTE, List.of(List.of("la_", "|", "", ""))),
            new CommitCase("erasing a melisma's first carrier ends the melisma on its syllable and removes the carriers after it",
                List.of(fourNoteMelisma()), SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("la", "", "", ""))),
            new CommitCase("erasing a syllable that starts a melisma removes its carriers",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet())),
                FIRST_NOTE, ERASE, FIRST_NOTE, List.of(List.of("", "", "", ""))),
            new CommitCase("erasing a syllable that starts a melisma removes its carriers past a rest inside it",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    crotchetRest(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet())),
                FIRST_NOTE, ERASE, FIRST_NOTE, List.of(List.of("", "", "", "", ""))),
            new CommitCase("erasing a paired grace note's word-final syllable removes the carrier on its host",
                List.of(List.of(pairedGrace(MELISMA_START), carrier(Lyric.Carrier.Kind.MELISMA_END), crotchet())),
                FIRST_NOTE, ERASE, FIRST_NOTE, List.of(List.of("", "", ""))),
            new CommitCase("erasing a syllable in the middle of a word leaves its word's carrier in its place",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    syllable("le", SyllableEnd.CONTINUES),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("hal-", "-", "lu"))),
            new CommitCase("erasing a middle syllable gives the carriers after it the kind of the word before it",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    syllable("le", SyllableEnd.CONTINUES_COMPOUND),
                    carrier(Lyric.Carrier.Kind.COMPOUND),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("hal-", "-", "-", "lu"))),
            new CommitCase("erasing the first syllable of a word removes the carriers after it",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END))),
                FIRST_NOTE, ERASE, FIRST_NOTE, List.of(List.of("", "", "lu"))),
            new CommitCase("erasing the last syllable of a word ends the word on the syllable before it",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END),
                    syllable("ja", SyllableEnd.WORD_END))),
                THIRD_NOTE, ERASE, THIRD_NOTE, List.of(List.of("hal", "", "", "ja"))),
            new CommitCase("erasing a word's carrier ends the word on the syllable before it",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("hal", "", "lu"))),
            new CommitCase("erasing an empty note left after a continuing syllable carries the word over it to its next syllable",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES), crotchet(), crotchet(), syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("hal-", "-", "-", "lu"))),
            new CommitCase("erasing an empty note left after a continuing syllable with no syllable after it ends the word",
                List.of(List.of(syllable("hal", SyllableEnd.CONTINUES), crotchet())),
                SECOND_NOTE, ERASE, SECOND_NOTE, List.of(List.of("hal", ""))),
            new CommitCase("a melisma run on from a paired grace note stops on its host",
                List.of(List.of(pairedGrace(null), crotchet(), crotchet())),
                FIRST_NOTE, RUN_MELISMA_ON, SECOND_NOTE, List.of(List.of("ta_", "|", ""))),
            new CommitCase("a melisma run on that reaches an empty paired grace note runs over it and stops on its host",
                List.of(List.of(crotchet(), pairedGrace(null), crotchet(), crotchet())),
                FIRST_NOTE, RUN_MELISMA_ON, THIRD_NOTE, List.of(List.of("ta_", "~", "|", ""))),
            new CommitCase("a melisma run on from a line's last note stops on the next line",
                List.of(List.of(crotchet()), List.of(crotchet())),
                FIRST_NOTE, RUN_MELISMA_ON, FIRST_OF_SECOND_LINE, List.of(List.of("ta_"), List.of("|"))),
            new CommitCase("a melisma run on from a carrier ends the melisma the carrier was under on the lyric before it",
                List.of(fourNoteMelisma()), SECOND_NOTE, RUN_MELISMA_ON, THIRD_NOTE,
                List.of(List.of("la", "ta_", "|", ""))),
            new CommitCase("a syllable that continued its word ends the word and opens the melisma extended back",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.CONTINUES)), List.of(crotchet())),
                FIRST_OF_SECOND_LINE, EXTEND_MELISMA_BACK, FIRST_OF_SECOND_LINE, List.of(List.of("la_"), List.of("|"))),
            new CommitCase("a melisma extended back from inside a word opens on the word's syllable",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN), crotchet())),
                THIRD_NOTE, EXTEND_MELISMA_BACK, THIRD_NOTE, List.of(List.of("la_", "~", "|"))),
            new CommitCase("a carrier that closed a melisma continues it when the melisma is extended back",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END)),
                    List.of(crotchet())),
                FIRST_OF_SECOND_LINE, EXTEND_MELISMA_BACK, FIRST_OF_SECOND_LINE,
                List.of(List.of("la_", "~"), List.of("|"))),
            new CommitCase("a melisma extended back onto a paired grace note stops on its host",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), pairedGrace(null), crotchet())),
                SECOND_NOTE, EXTEND_MELISMA_BACK, THIRD_NOTE, List.of(List.of("la_", "~", "|"))),
            new CommitCase("a melisma extended back from an empty note it already ran over stops there",
                List.of(List.of(
                    syllable(SYLLABLE, SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    crotchet(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    crotchet())),
                THIRD_NOTE, EXTEND_MELISMA_BACK, THIRD_NOTE, List.of(List.of("la_", "~", "|", "", ""))),
            new CommitCase("a melisma extended back over a syllable replaces it with the melisma's stop",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), syllable("ta", SyllableEnd.WORD_END))),
                SECOND_NOTE, EXTEND_MELISMA_BACK, SECOND_NOTE, List.of(List.of("la_", "|"))),
            new CommitCase("a word continued onto an empty note after a continuing syllable gives it the word's carrier",
                List.of(List.of(syllable("hal", SyllableEnd.CONTINUES_COMPOUND), crotchet())),
                SECOND_NOTE, CONTINUE_WORD, SECOND_NOTE, List.of(List.of("hal--", "--"))),
            new CommitCase("a word continued onto a note that holds the word's carrier leaves it as it is",
                List.of(List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, CONTINUE_WORD, SECOND_NOTE, List.of(List.of("hal-", "-", "lu")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commitCases")
    void testACommittedEditRepairsTheWordsAndMelismasAroundIt(CommitCase testCase) {
        var song = songOfLines(testCase.lines());
        var chain = song.getLine(testCase.at().lineIndex()).lyricChain(Song.Script.LATIN);
        var returned = new AtomicReference<@Nullable LyricPosition<Line>>();

        song.withModification(() -> returned.set(chain.commit(testCase.at().elementIndex(), testCase.edit())));

        assertThat(returned.get()).isEqualTo(testCase.returned().in(song));
        assertThat(notation(song)).isEqualTo(testCase.expected());
    }

    @Test
    void testTheCommitCasesCoverEveryEdit() {
        assertThat(commitCases().<Class<?>>map(testCase -> testCase.edit().getClass()).distinct())
            .containsExactlyInAnyOrderElementsOf(sealedLeaves(LyricEdit.class).toList());
    }

    /**
     * An edit that {@link LyricChain#commit} refuses.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param at          the element edited
     * @param edit        the edit
     */
    private record RefusalCase(String description, List<List<StaffElement>> lines, SongPlace at, LyricEdit edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RefusalCase> refusalCases() {
        return Stream.of(
            new RefusalCase("a melisma run on from the song's last note",
                List.of(List.of(crotchet())), FIRST_NOTE, RUN_MELISMA_ON),
            new RefusalCase("a melisma run on into a repeat",
                List.of(List.of(crotchet(), repeatLeft(), crotchet())), FIRST_NOTE, RUN_MELISMA_ON),
            new RefusalCase("a melisma run on onto a note that holds a syllable",
                List.of(List.of(crotchet(), syllable(SYLLABLE, SyllableEnd.WORD_END))), FIRST_NOTE, RUN_MELISMA_ON),
            new RefusalCase("a melisma run on onto a paired grace note that holds a syllable",
                List.of(List.of(
                    crotchet(),
                    pairedGrace(new Lyric.Syllable(text(SYLLABLE), SyllableEnd.WORD_END)),
                    crotchet(),
                    crotchet())),
                FIRST_NOTE, RUN_MELISMA_ON),
            new RefusalCase("a melisma extended back from the song's first note",
                List.of(List.of(crotchet())), FIRST_NOTE, EXTEND_MELISMA_BACK),
            new RefusalCase("a melisma extended back across a repeat",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), repeatLeft(), crotchet())),
                THIRD_NOTE, EXTEND_MELISMA_BACK),
            new RefusalCase("a word continued onto a note that holds a syllable",
                List.of(List.of(syllable("hal", SyllableEnd.CONTINUES), syllable("lu", SyllableEnd.WORD_END))),
                SECOND_NOTE, CONTINUE_WORD),
            new RefusalCase("a word continued onto a melisma carrier",
                List.of(fourNoteMelisma()), SECOND_NOTE, CONTINUE_WORD),
            new RefusalCase("a word continued onto a note after a word-final syllable",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), crotchet())), SECOND_NOTE, CONTINUE_WORD)
        );
    }

    @ParameterizedTest(name = "{0} is refused")
    @MethodSource("refusalCases")
    void testARefusedEditWritesNothing(RefusalCase testCase) {
        var song = songOfLines(testCase.lines());
        var before = notation(song);
        var chain = song.getLine(testCase.at().lineIndex()).lyricChain(Song.Script.LATIN);
        var returned = new AtomicReference<@Nullable LyricPosition<Line>>(testCase.at().in(song));

        song.withModification(() -> returned.set(chain.commit(testCase.at().elementIndex(), testCase.edit())));

        assertThat(returned.get()).isNull();
        assertThat(notation(song)).isEqualTo(before);
    }

    /**
     * An edit that {@link LyricChain#commit} makes and that leaves the lyric as it was.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param at          the element edited
     * @param edit        the edit
     */
    private record NoChangeCase(String description, List<List<StaffElement>> lines, SongPlace at, LyricEdit edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** The text of a syllable that no {@link #noChangeCases()} row stores. */
    private static final String CHANGED_SYLLABLE = "zo";

    private static List<StaffElement> wordWithCarrier() {
        return List.of(
            syllable("hal", SyllableEnd.CONTINUES),
            carrier(Lyric.Carrier.Kind.HYPHEN),
            syllable("lu", SyllableEnd.WORD_END));
    }

    static Stream<NoChangeCase> noChangeCases() {
        return Stream.of(
            new NoChangeCase("a word-final syllable written over the same syllable",
                List.of(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END))), FIRST_NOTE, wordFinal(SYLLABLE)),
            new NoChangeCase("a hyphenated syllable written over the same syllable",
                List.of(wordWithCarrier()), FIRST_NOTE,
                new LyricEdit.Write(LyricWrite.syllable("hal", SyllableEnd.CONTINUES))),
            new NoChangeCase("a melisma's syllable written over the same syllable",
                List.of(fourNoteMelisma()), FIRST_NOTE, new LyricEdit.Write(new LyricWrite.Store(MELISMA_START))),
            new NoChangeCase("a word's carrier written over the same carrier",
                List.of(wordWithCarrier()), SECOND_NOTE,
                new LyricEdit.Write(new LyricWrite.Store(new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN)))),
            new NoChangeCase("an erase on an empty note",
                List.of(List.of(crotchet())), FIRST_NOTE, ERASE),
            new NoChangeCase("a word continued onto a note that holds the word's carrier",
                List.of(wordWithCarrier()), SECOND_NOTE, CONTINUE_WORD)
        );
    }

    /**
     * After the edit, the test writes a different syllable on the same element and checks that the
     * recorder records it. Without that check, a recorder that records nothing passes the test.
     */
    @ParameterizedTest(name = "{0} records no change")
    @MethodSource("noChangeCases")
    void testAnEditThatLeavesTheLyricAsItWasRecordsNoChange(NoChangeCase testCase) {
        var song = songOfLines(testCase.lines());
        var chain = song.getLine(testCase.at().lineIndex()).lyricChain(Song.Script.LATIN);
        var index = testCase.at().elementIndex();
        var recorder = new BatchReplay.BatchRecorder();

        try {
            song.withModification(() -> chain.commit(index, testCase.edit()));

            assertThat(recorder.batches()).allMatch(List::isEmpty);

            song.withModification(() -> chain.commit(index, wordFinal(CHANGED_SYLLABLE)));

            assertThat(recorder.batches())
                .as("a write that changes the lyric is recorded")
                .anyMatch(batch -> !batch.isEmpty());
        } finally {
            recorder.dispose();
        }
    }

    private static Stream<Class<?>> sealedLeaves(Class<?> type) {
        var permitted = type.getPermittedSubclasses();

        return permitted == null || permitted.length == 0
            ? Stream.of(type)
            : Stream.of(permitted).flatMap(LyricChainTest::sealedLeaves);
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
