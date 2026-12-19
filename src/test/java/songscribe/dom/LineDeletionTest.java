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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.inEachScript;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.annotatedBar;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * What {@link Line#deleteRange} leaves of the lyrics around the range it removes, what
 * {@link Song#deleteLine} leaves of the lyrics on the other lines, in place of the sole line and at
 * the end of the song, and the order {@link Line#deleteRanges} takes several ranges in.
 *
 * <p>The deletion an edit performs, as against the {@link Line#removeRange} primitive beneath it.
 * The lyric cases are a corpus test of these rules, in each script:
 * <ul>
 *   <li>A syllable goes with its note, so a deleted paired grace note leaves its host with no
 *       lyric.</li>
 *   <li>A word that lost its end ends on the syllable before the gap, one that lost its beginning
 *       begins on the syllable after it, one that lost only middle syllables stays one word, and
 *       one left with a single syllable is a single-syllable word.</li>
 *   <li>A melisma whose syllable is deleted loses its carriers. A melisma that loses only notes
 *       under it closes on the last note left under it, and its syllable is an ordinary one when
 *       no note is left.</li>
 *   <li>A deleted element with no lyric changes no lyric and stops no repair beside it.</li>
 *   <li>A deleted line takes with it every word that has some of its syllables on that line and
 *       others on another line. To any other word and to a melisma, it is a gap like any other.</li>
 * </ul>
 *
 * <p>A deletion that takes the note a tie ends on, by {@link Line#removeRange} or
 * {@link Song#deleteLine}, unties the tie's anchor and reports nothing, so the anchor is never
 * tied to whatever its walk reaches once the note is gone. Each does so whatever the same edit put
 * in the note's place first.
 */
class LineDeletionTest extends UnitTest {

    /** The indices of a lyric fixture's third and fourth elements. */
    private static final int THIRD = 2;
    private static final int FOURTH = 3;

    /**
     * One deletion, and the lyrics the line is left with.
     *
     * @param script      the script of every lyric in the case
     * @param description the case, which the test's display name gives in front of the script
     * @param elements    the line's elements, in order
     * @param named       the range the caller names, before widening
     * @param expected    what {@link LyricNotes#notation(Script, Line)} must read off the line
     *                    afterwards
     */
    private record LyricCase(
        Script script, String description, List<StaffElement> elements, StaffElementRun.ElementRange named,
        List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<Named<LyricCase>> lyricCases() {
        return inEachScript(LineDeletionTest::lyricCasesIn);
    }

    private static Stream<LyricCase> lyricCasesIn(Script script) {
        return Stream.of(
            new LyricCase(script, "a word that loses its last syllable ends on the one before",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("hel")),
            new LyricCase(script, "a word that loses its first syllable begins on the next",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(0),
                List.of("lo")),
            new LyricCase(script, "a word that loses a middle syllable stays one word",
                List.of(syllable(script, "a", SyllableEnd.CONTINUES), syllable(script, "b", SyllableEnd.CONTINUES),
                    syllable(script, "c", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("a-", "c")),
            new LyricCase(script, "a word that loses its first syllable loses the carriers after it",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), carrier(script, Lyric.Carrier.Kind.HYPHEN),
                    syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(0),
                List.of("", "lo")),
            new LyricCase(script, "a word that loses its last syllable loses the carriers before it",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), carrier(script, Lyric.Carrier.Kind.HYPHEN),
                    syllable(script, "lo", SyllableEnd.WORD_END), syllable(script, "ja", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(THIRD),
                List.of("hel", "", "ja")),
            new LyricCase(script,
                "a word that loses a middle syllable gives the carriers after it the kind of the one before",
                List.of(syllable(script, "a", SyllableEnd.CONTINUES),
                    syllable(script, "b", SyllableEnd.CONTINUES_COMPOUND),
                    carrier(script, Lyric.Carrier.Kind.COMPOUND), syllable(script, "c", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("a-", "-", "c")),
            new LyricCase(script, "a word that loses a note sung on one of its syllables stays one word",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), carrier(script, Lyric.Carrier.Kind.HYPHEN),
                    syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("hel-", "lo")),
            new LyricCase(script, "a word that loses every syllable but its first is a single syllable",
                List.of(syllable(script, "a", SyllableEnd.CONTINUES), syllable(script, "b", SyllableEnd.CONTINUES),
                    syllable(script, "c", SyllableEnd.CONTINUES), syllable(script, "d", SyllableEnd.WORD_END)),
                new StaffElementRun.ElementRange(1, FOURTH),
                List.of("a")),
            new LyricCase(script, "two words that each lose a syllable do not join",
                List.of(syllable(script, "a", SyllableEnd.CONTINUES), syllable(script, "b", SyllableEnd.WORD_END),
                    syllable(script, "c", SyllableEnd.CONTINUES), syllable(script, "d", SyllableEnd.WORD_END)),
                new StaffElementRun.ElementRange(1, THIRD),
                List.of("a", "d")),
            new LyricCase(script, "a rest deleted from inside a word changes no lyric",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), crotchetRest(),
                    syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("hel-", "lo")),
            new LyricCase(script, "a barline beside the range does not hide the syllable behind it",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), singleBarline(),
                    syllable(script, "lo", SyllableEnd.WORD_END)),
                StaffElementRun.ElementRange.single(THIRD),
                List.of("hel", "")),
            new LyricCase(script, "a word whose last syllable starts a melisma loses that syllable and its carrier",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), syllable(script, "lo", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("hel", "")),
            new LyricCase(script,
                "a word whose last syllable starts a melisma loses the carrier and keeps the syllable",
                List.of(syllable(script, "hel", SyllableEnd.CONTINUES), syllable(script, "lo", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(THIRD),
                List.of("hel-", "lo")),
            new LyricCase(script, "a melisma that loses its syllable loses its extender and its carriers",
                List.of(syllable(script, "la", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(0),
                List.of("", "")),
            new LyricCase(script, "a melisma that loses its close closes on the note before",
                List.of(syllable(script, "la", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(THIRD),
                List.of("la_", "|")),
            new LyricCase(script, "a melisma that loses a note inside it keeps its close",
                List.of(syllable(script, "la", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(1),
                List.of("la_", "|")),
            new LyricCase(script, "a melisma that loses every note under it is an ordinary syllable",
                List.of(syllable(script, "la", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                new StaffElementRun.ElementRange(1, THIRD),
                List.of("la")),
            new LyricCase(script, "a rest in front of a deleted close does not leave the melisma open",
                List.of(syllable(script, "la", SyllableEnd.MELISMA), crotchetRest(),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(THIRD),
                List.of("la", "")),
            new LyricCase(script, "a paired grace note deleted alone takes its syllable, and its host is left empty",
                List.of(pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.MELISMA)),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                StaffElementRun.ElementRange.single(0),
                List.of("")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricCases")
    void testDeleteRangeLeavesWholeWordsAndWholeMelismas(LyricCase testCase) {
        var line = lineHolding(testCase.elements());

        line.deleteRange(line.effectiveRange(testCase.named()));

        assertThat(LyricNotes.notation(testCase.script(), line)).isEqualTo(testCase.expected());
    }

    /**
     * One line deleted from a song of three, and the lyrics the two remaining lines are left with.
     *
     * @param script      the script of every lyric in the case
     * @param description the case, which the test's display name gives in front of the script
     * @param lines       the song's three lines, in order
     * @param deleted     the index of the line that is deleted
     * @param expected    what {@link LyricNotes#notation(Script, Song)} must read off the song
     *                    afterwards. The final double barline that the deletion of the last line adds
     *                    has an empty entry.
     */
    private record LineDeletionCase(
        Script script, String description, List<List<StaffElement>> lines, int deleted, List<List<String>> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final int FIRST_LINE = 0;
    private static final int MIDDLE_LINE = 1;
    private static final int LAST_LINE = 2;

    static Stream<Named<LineDeletionCase>> lineDeletionCases() {
        return inEachScript(LineDeletionTest::lineDeletionCasesIn);
    }

    private static Stream<LineDeletionCase> lineDeletionCasesIn(Script script) {
        return Stream.of(
            new LineDeletionCase(script, "a word that ended on the line and one that began there are both deleted",
                List.of(
                    List.of(syllable(script, "say", SyllableEnd.WORD_END),
                        syllable(script, "hel", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "lo", SyllableEnd.WORD_END),
                        syllable(script, "wor", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "ld", SyllableEnd.WORD_END),
                        syllable(script, "now", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("say", ""), List.of("", "now"))),
            new LineDeletionCase(script, "a word that ran through the line is deleted on both sides of the gap",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of(""), List.of(""))),
            new LineDeletionCase(script, "a word that ended on the line goes with every syllable and carrier before it",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES), carrier(script, Lyric.Carrier.Kind.HYPHEN),
                        syllable(script, "b", SyllableEnd.CONTINUES_COMPOUND),
                        carrier(script, Lyric.Carrier.Kind.COMPOUND)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "x", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("", "", "", ""), List.of("x"))),
            new LineDeletionCase(script, "a word that began on the line goes with the melisma of its last syllable",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA),
                        carrier(script, Lyric.Carrier.Kind.MELISMA_END), syllable(script, "y", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("x"), List.of("", "", "", "y"))),
            new LineDeletionCase(script, "a word that crosses an empty line stays one word across the gap",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("a-"), List.of("c"))),
            new LineDeletionCase(script, "a word whose carrier filled the line stays one word across the gap",
                List.of(
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(carrier(script, Lyric.Carrier.Kind.HYPHEN)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("a-"), List.of("c"))),
            new LineDeletionCase(script, "a word that began on the line goes with its carriers on the next line",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(carrier(script, Lyric.Carrier.Kind.HYPHEN), syllable(script, "c", SyllableEnd.WORD_END))),
                MIDDLE_LINE,
                List.of(List.of("x"), List.of("", ""))),
            new LineDeletionCase(script, "a melisma that lost only notes under its extender closes across the gap",
                List.of(
                    List.of(syllable(script, "la", SyllableEnd.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA_END))),
                MIDDLE_LINE,
                List.of(List.of("la_"), List.of("|"))),
            new LineDeletionCase(script, "a melisma that lost its syllable leaves its notes with no lyric",
                List.of(
                    List.of(crotchet()),
                    List.of(syllable(script, "la", SyllableEnd.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA_END))),
                MIDDLE_LINE,
                List.of(List.of(""), List.of(""))),
            new LineDeletionCase(script, "a word that began on the first line goes with its syllables on the next line",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END), syllable(script, "a", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "b", SyllableEnd.CONTINUES), syllable(script, "c", SyllableEnd.WORD_END),
                        syllable(script, "y", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "z", SyllableEnd.WORD_END))),
                FIRST_LINE,
                List.of(List.of("", "", "y"), List.of("z"))),
            new LineDeletionCase(script,
                "a melisma that lost its syllable on the first line leaves its notes with no lyric",
                List.of(
                    List.of(syllable(script, "la", SyllableEnd.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA),
                        carrier(script, Lyric.Carrier.Kind.MELISMA_END),
                        syllable(script, "x", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "y", SyllableEnd.WORD_END))),
                FIRST_LINE,
                List.of(List.of("", "", "x"), List.of("y"))),
            new LineDeletionCase(script,
                "a word that ended on the last line goes with its syllables on the line before",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "y", SyllableEnd.WORD_END), syllable(script, "a", SyllableEnd.CONTINUES),
                        syllable(script, "b", SyllableEnd.CONTINUES)),
                    List.of(syllable(script, "c", SyllableEnd.WORD_END))),
                LAST_LINE,
                List.of(List.of("x"), List.of("y", "", "", ""))),
            new LineDeletionCase(script,
                "a melisma that lost its notes on the last line closes on the last note before it",
                List.of(
                    List.of(syllable(script, "x", SyllableEnd.WORD_END)),
                    List.of(syllable(script, "la", SyllableEnd.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(script, Lyric.Carrier.Kind.MELISMA),
                        carrier(script, Lyric.Carrier.Kind.MELISMA_END))),
                LAST_LINE,
                List.of(List.of("x"), List.of("la_", "|", "")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineDeletionCases")
    void testDeleteLineLeavesWholeWordsAndWholeMelismasAndUndoRestoresTheLyrics(LineDeletionCase testCase) {
        var song = SongFactory.songOfLines(testCase.lines());
        var script = testCase.script();
        var before = LyricNotes.notation(script, song);
        var recorder = new BatchRecorder(song);

        try {
            song.withModification(() -> song.deleteLine(testCase.deleted()));

            assertThat(LyricNotes.notation(script, song)).isEqualTo(testCase.expected());

            recorder.edits().getFirst().undo();

            assertThat(LyricNotes.notation(script, song))
                .as("undo restores the lyrics of every line")
                .isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }

    @Test
    void testDeletingTheSoleLineLeavesAFreshLineInItsOwnKeyAndUndoRestoresTheLine() {
        var ownKey = Key.TWO_SHARPS;
        var song = SongFactory.buildSong(draft -> {
            draft.line().setKey(ownKey);
            SongFactory.notesAroundKeyChange(draft, Key.THREE_FLATS);
            draft.append(repeatRight());
        });
        var soleLine = song.getLine(0);
        var elements = List.copyOf(soleLine.getElements());
        var recorder = new BatchRecorder(song);

        try {
            song.withModification(() -> song.deleteLine(0));

            assertThat(song.lineCount()).isEqualTo(1);

            var freshLine = song.getLine(0);

            assertThat(freshLine).isNotSameAs(soleLine);
            assertThat(freshLine.getKey()).as("the key change later in the old line does not reach it").isEqualTo(ownKey);
            assertThat(freshLine.getElements())
                .extracting(StaffElement::getType)
                .containsExactly(ElementType.FINAL_DOUBLE_BARLINE);

            recorder.edits().getFirst().undo();

            assertThat(song.getLines()).containsExactly(soleLine);
            assertThat(soleLine.getKey()).isEqualTo(ownKey);
            assertThat(soleLine.getElements()).containsExactlyElementsOf(elements);
        } finally {
            recorder.dispose();
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"|: 3 3 :|:", "3 3 :|:"})
    void testDeletingTheLastLineEndsTheSongInTheClosingRepeatBeforeItAndUndoRestoresTheSong(String lineBefore) {
        var song = compactSong(
            LINE_KEY,
            (lineIndex, line, token) -> ":|:".equals(token)
                ? annotatedBar(ElementType.REPEAT_LEFT_RIGHT)
                : SongFactory.compactElement(token),
            lineBefore, "3 3");
        var annotation = song.getLine(0).getElements().getLast().findAttachment(AttachmentKind.ANNOTATION);

        assertThat(annotation).as("the fixture reaches the case only if the repeat is annotated").isNotNull();

        assertAfterDeletingTheLastLineThatUndoRestoresTheSong(song, newLastLine -> {
            var terminal = newLastLine.getElements().getLast();

            assertThat(terminal.getType()).isEqualTo(ElementType.REPEAT_RIGHT);

            var keptAnnotation = terminal.findAttachment(AttachmentKind.ANNOTATION);

            assertThat(keptAnnotation).isNotNull();
            assertThat(keptAnnotation.getAnnotation()).isEqualTo(annotation.getAnnotation());

            var sections = RepeatSections.from(song);

            assertThat(sections.unclosedOpeners()).isEmpty();
            assertThat(sections.unopenedClosers()).isEmpty();
        });
    }

    /**
     * The last line deleted from a song of two lines.
     *
     * @param lineBefore the first line, in compact notation
     * @param expected   the types on the first line afterwards
     */
    private record LastLineCase(String description, String lineBefore, List<ElementType> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LastLineCase> lastLineCases() {
        return Stream.of(
            new LastLineCase("the terminal follows a note", "3",
                List.of(ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE)),
            new LastLineCase("the terminal takes the place of a single barline", "3 |",
                List.of(ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE)),
            new LastLineCase("the terminal takes the place of a double barline", "3 ||",
                List.of(ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE)),
            new LastLineCase("the terminal follows an opening repeat", "3 |:",
                List.of(ElementType.CROTCHET, ElementType.REPEAT_LEFT, ElementType.FINAL_DOUBLE_BARLINE)),
            new LastLineCase("a closing repeat is the terminal", "3 :|",
                List.of(ElementType.CROTCHET, ElementType.REPEAT_RIGHT)),
            new LastLineCase("the terminal is the one element of an empty line", "",
                List.of(ElementType.FINAL_DOUBLE_BARLINE)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lastLineCases")
    void testDeletingTheLastLineEndsTheLineBeforeItInATerminalAndUndoRestoresTheSong(LastLineCase testCase) {
        var song = compactSong(LINE_KEY, testCase.lineBefore(), "3 3");

        assertAfterDeletingTheLastLineThatUndoRestoresTheSong(song, newLastLine ->
            assertThat(newLastLine.getElements())
                .extracting(StaffElement::getType)
                .containsExactlyElementsOf(testCase.expected()));
    }

    @Test
    void testDeletingTheLineAfterAClosingRepeatKeepsTheRepeat() {
        var song = compactSong(LINE_KEY, "3 :|", "3 3");
        var repeat = song.getLine(0).getElements().getLast();

        song.withModification(() -> song.deleteLine(1));

        assertThat(song.getLine(0).getElements().getLast()).isSameAs(repeat);
    }

    @Test
    void testDeletingTheFirstLineLeavesTheNextLineInTheKeyItRanInAndUndoRestoresTheSong() {
        var song = compactSong(LINE_KEY, "3 | K:" + Key.TWO_SHARPS.name() + " 3", "3 3");
        var keyBefore = song.getLine(1).getRunningKey();
        var before = SongReading.from(song);
        var recorder = new BatchRecorder(song);

        assertThat(keyBefore).as("the fixture reaches the case only if the line runs in another key")
            .isEqualTo(Key.TWO_SHARPS);

        try {
            song.withModification(() -> song.deleteLine(0));

            assertThat(song.lineCount()).isEqualTo(1);
            assertThat(song.getLine(0).getKey()).isEqualTo(keyBefore);

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }

    /**
     * Deletes the last line of {@code song}, runs {@code assertion} on the line that is then last, and
     * asserts that one undo restores the song.
     */
    private static void assertAfterDeletingTheLastLineThatUndoRestoresTheSong(Song song, Consumer<Line> assertion) {
        var before = SongReading.from(song);
        var recorder = new BatchRecorder(song);

        try {
            song.withModification(() -> song.deleteLine(song.lineCount() - 1));

            assertion.accept(song.getLines().getLast());

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }

    @Test
    void testDeleteRangeLeavesNoGlissandoIntoTheRange() {
        var source = crotchet();
        source.setSlide(Slide.GLISSANDO);
        var line = lineHolding(List.of(source, crotchet(), crotchet()));

        line.deleteRange(line.effectiveRange(StaffElementRun.ElementRange.single(1)));

        assertThat(source.getSlide()).isNull();
    }

    /** The key the fixture line runs in, and the one both its key changes restate. */
    private static final Key LINE_KEY = Key.NO_ACCIDENTALS;

    private static final int FIRST_BARLINE_INDEX = 1;
    private static final int FIRST_KEY_CHANGE_INDEX = 2;
    private static final int MIDDLE_NOTE_INDEX = 3;
    private static final int SECOND_BARLINE_INDEX = 4;
    private static final int SECOND_KEY_CHANGE_INDEX = 5;
    private static final int LAST_NOTE_INDEX = 6;

    /**
     * A line in {@link #LINE_KEY} holding {@code note, barline, key change, note, barline,
     * key change, note} — two complete pairs with a note either side of each.
     *
     * @return the elements in the order they stand on the line, so a case can name survivors by
     *     the index they were built at
     */
    private static List<StaffElement> fixtureElements() {
        return List.of(
            crotchet(), singleBarline(), keyChange(LINE_KEY),
            crotchet(), singleBarline(), keyChange(LINE_KEY),
            crotchet());
    }

    private static Line lineHolding(List<StaffElement> elements) {
        var line = detachedLine();

        line.setKey(LINE_KEY);

        for (var element : elements) {
            line.addElement(element);
        }

        return line;
    }

    /** The elements standing on {@code line}, in order, for an identity comparison. */
    private static List<StaffElement> elementsOf(Line line) {
        var standing = new ArrayList<StaffElement>();

        for (var index = 0; index < line.effectiveElementCount(); index++) {
            standing.add(line.getElement(index));
        }

        return standing;
    }

    private static List<StaffElement> at(List<StaffElement> elements, List<Integer> indices) {
        return indices.stream().map(elements::get).toList();
    }

    @Test
    void testDeleteRangesRemovesTheElementsEveryRangeNamed() {
        var elements = fixtureElements();
        var line = lineHolding(elements);

        line.deleteRanges(List.of(
            line.effectiveRange(
                new StaffElementRun.ElementRange(FIRST_BARLINE_INDEX, FIRST_KEY_CHANGE_INDEX)),
            line.effectiveRange(
                new StaffElementRun.ElementRange(SECOND_BARLINE_INDEX, SECOND_KEY_CHANGE_INDEX))));

        assertThat(elementsOf(line))
            .as("taken in ascending order the first removal would shift the second range onto the "
                + "wrong elements, so both pairs gone and every note standing is the ordering's "
                + "whole claim")
            .containsExactlyElementsOf(at(elements, List.of(0, MIDDLE_NOTE_INDEX, LAST_NOTE_INDEX)));
    }

    private static final int TIED = 3;
    private static final int OTHER = 4;

    /**
     * A song with one tie, and a deletion that takes the note the tie ends on.
     *
     * @param description the deletion, as the test's display name
     * @param lines       the song's lines in compact notation
     * @param anchor      where the tie's anchor stands
     * @param deletion    makes the deletion, inside a modification bracket
     */
    private record DeletedEndCase(String description, String[] lines, Cursor anchor, Consumer<Song> deletion) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deletedEndCases")
    void testDeletingTheNoteATieEndsOnUntiesTheAnchorAndReportsNothing(DeletedEndCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, testCase.lines());
        var anchor = (NoteElement) song.getLine(testCase.anchor().lineIndex()).getElement(testCase.anchor().index());

        assertThat(anchor.tie()).as("the fixture reaches the case only if the anchor is tied").isNotNull();

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> testCase.deletion().accept(song));

            assertThat(anchor.isTiedToNext()).isFalse();
            assertThat(reports.reports().stream().flatMap(List::stream))
                .noneMatch(change -> change.heading().equals(ChangeHeading.TIES_REMOVED));
        });
    }

    static Stream<DeletedEndCase> deletedEndCases() {
        var firstNote = new Cursor(0, 0);

        return Stream.of(
            new DeletedEndCase("removing the end within its line",
                new String[] {TIED + " ~ " + TIED + " " + OTHER}, firstNote,
                song -> song.getLine(0).removeRange(StaffElementRun.ElementRange.single(1))),
            new DeletedEndCase("removing the end within its line, after the same edit put a rest in its place",
                new String[] {TIED + " ~ " + TIED + " " + TIED}, firstNote,
                song -> {
                    var line = song.getLine(0);
                    line.setElement(1, crotchetRest());
                    line.removeRange(StaffElementRun.ElementRange.single(1));
                }),
            new DeletedEndCase("removing the end that starts the next line",
                new String[] {TIED + " ~", TIED + " " + OTHER, "" + TIED}, firstNote,
                song -> song.getLine(1).removeRange(StaffElementRun.ElementRange.single(0))),
            new DeletedEndCase("removing the line the end is in, which brings up a note at another pitch",
                new String[] {TIED + " ~", "" + TIED, OTHER + " " + TIED}, firstNote,
                song -> song.deleteLine(1)),
            new DeletedEndCase("removing the line the end is in, which brings up a note at the anchor's pitch",
                new String[] {TIED + " ~", "" + TIED, TIED + " " + OTHER}, firstNote,
                song -> song.deleteLine(1)),
            new DeletedEndCase("removing the line the end is in, after the same edit put a rest in the end's place",
                new String[] {TIED + " ~", "" + TIED, TIED + " " + OTHER}, firstNote,
                song -> {
                    song.getLine(1).setElement(0, crotchetRest());
                    song.deleteLine(1);
                }),
            new DeletedEndCase("removing the line the end is in, after the same edit left it only a tie separator",
                new String[] {TIED + " ~", "" + TIED, TIED + " " + OTHER}, firstNote,
                song -> {
                    song.getLine(1).setElement(0, singleBarline());
                    song.deleteLine(1);
                })
        );
    }
}
