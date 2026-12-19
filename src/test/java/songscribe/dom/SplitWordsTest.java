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
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.inEachScript;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * Where {@link SplitWords} finds the words that a new or a deleted line splits, and what
 * {@link Song#insertEmptyLine} leaves of the lyrics on the two sides of the new line. What
 * {@link Song#deleteLine} leaves of them is tested in {@link LineDeletionTest}.
 */
class SplitWordsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int MIDDLE_LINE = 1;
    private static final int LAST_LINE = 2;

    /**
     * @param lines    the song's three lines, in order
     * @param deleted  the index of the line that is deleted
     * @param expected the place of the words that the deletion splits
     */
    private record DeletionCase(
        String description, List<List<StaffElement>> lines, int deleted, SplitWords.@Nullable Place expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<Named<DeletionCase>> deletionCases() {
        var wordsInTwoScripts = new DeletionCase("a Latin word enters and a Bengali word leaves",
            List.of(
                List.of(syllable(Script.LATIN, "a", SyllableEnd.CONTINUES)),
                List.of(
                    withLyric(syllable(Script.LATIN, "b", SyllableEnd.WORD_END), Script.BENGALI,
                        new Lyric.Syllable(text("c"), SyllableEnd.CONTINUES))),
                List.of(syllable(Script.BENGALI, "d", SyllableEnd.WORD_END))),
            MIDDLE_LINE, SplitWords.Place.BOTH);

        return Stream.concat(
            inEachScript(SplitWordsTest::deletionCasesIn),
            Stream.of(Named.of(wordsInTwoScripts.description(), wordsInTwoScripts)));
    }

    private static Stream<DeletionCase> deletionCasesIn(Script script) {
        return Stream.of(
            new DeletionCase("no word crosses",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, null),
            new DeletionCase("a word enters",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, SplitWords.Place.END_OF_PREVIOUS_LINE),
            new DeletionCase("a word leaves",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "b", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, SplitWords.Place.START_OF_NEXT_LINE),
            new DeletionCase("one word enters and another leaves",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END), syllable(script, "c", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "d", SyllableEnd.WORD_END))),
                MIDDLE_LINE, SplitWords.Place.BOTH),
            new DeletionCase("one word runs through and has a syllable on the line",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, SplitWords.Place.END_OF_PREVIOUS_LINE),
            new DeletionCase("one word runs through and has only a carrier on the line",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(carrier(script, Lyric.Carrier.Kind.HYPHEN)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, null),
            new DeletionCase("a melisma enters",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE, null),
            new DeletionCase("a word leaves the first line",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                FIRST_LINE, SplitWords.Place.START_OF_NEXT_LINE),
            new DeletionCase("a word enters the last line",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "b", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                LAST_LINE, SplitWords.Place.END_OF_PREVIOUS_LINE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deletionCases")
    void testOfLineDeletionFindsTheWordsWithSyllablesOnAndOffTheLine(DeletionCase testCase) {
        var song = SongFactory.songOfLines(testCase.lines());

        assertThat(SplitWords.ofLineDeletion(song.getLine(testCase.deleted())).place()).isEqualTo(testCase.expected());
    }

    /**
     * @param script   the script of every lyric in the case
     * @param lines    the song's lines, in order
     * @param index    the index that the new line takes
     * @param isSplit  whether the new line splits a word
     * @param expected what {@link LyricNotes#notation(Script, Song)} must read off the song afterwards
     */
    private record InsertionCase(
        Script script, String description, List<List<StaffElement>> lines, int index, boolean isSplit,
        List<List<String>> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<Named<InsertionCase>> insertionCases() {
        return inEachScript(SplitWordsTest::insertionCasesIn);
    }

    private static Stream<InsertionCase> insertionCasesIn(Script script) {
        return Stream.of(
            new InsertionCase(script, "a word that crosses the place is deleted on both lines",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END), syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END), syllable(script, "y", SyllableEnd.WORD_END))),
                1, true,
                List.of(List.of("x", ""), List.of(), List.of("", "y"))),
            new InsertionCase(script, "a word that ends at the place stays",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END))),
                1, false,
                List.of(List.of("a"), List.of(), List.of("b"))),
            new InsertionCase(script, "a word that still waits for its next syllable keeps its hyphen",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(crotchet())),
                1, false,
                List.of(List.of("a-"), List.of(), List.of(""))),
            new InsertionCase(script, "a word does not cross a repeat",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES), repeatRight()),
                    List.of(syllable(script, "b", SyllableEnd.WORD_END))),
                1, false,
                List.of(List.of("a-", ""), List.of(), List.of("b"))),
            new InsertionCase(script, "a melisma stops on the last note before the place",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA_END),
                        syllable(script, "b", SyllableEnd.WORD_END))),
                1, false,
                List.of(List.of("a_", "|"), List.of(), List.of("", "b"))),
            new InsertionCase(script, "a melisma with no note before the place becomes an ordinary syllable",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA_END))),
                1, false,
                List.of(List.of("a"), List.of(), List.of(""))),
            new InsertionCase(script, "a line in front of the first one changes no lyric",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES),
                        syllable(script, "b", SyllableEnd.WORD_END))),
                0, false,
                List.of(List.of(), List.of("a-", "b")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testInsertEmptyLineDeletesTheSplitWordStopsTheMelismaAndUndoRestoresBoth(InsertionCase testCase) {
        var song = SongFactory.songOfLines(testCase.lines());
        var script = testCase.script();
        var before = LyricNotes.notation(script, song);
        var recorder = new BatchRecorder(song);

        assertThat(SplitWords.ofLineInsertion(song, testCase.index()).place())
            .isEqualTo(testCase.isSplit() ? SplitWords.Place.END_OF_PREVIOUS_LINE : null);

        try {
            song.insertEmptyLine(testCase.index());

            assertThat(LyricNotes.notation(script, song)).isEqualTo(testCase.expected());

            recorder.edits().getFirst().undo();

            assertThat(LyricNotes.notation(script, song)).as("one undo restores the lyrics").isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }
}
