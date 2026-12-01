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
import songscribe.io.StoredLyric;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.extendAt;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllabicAt;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * Where a chain goes from one line to the next: {@link LyricPosition#nextSyllableSlot} and
 * {@link LyricChain#coveringLyricSpan} cross a line break and stop at a repeat, and
 * {@link LyricChain#write}, {@link LyricChain#markMelismaCarrierRun} and
 * {@link LyricChain#buildBackwardChain} carry a word or a melisma across one. A melisma that an
 * edit runs on or extends back never stops on a paired grace note.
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

    static Stream<WalkCase> nextSyllableSlotCases() {
        return Stream.of(
            new WalkCase("it crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet()), List.of(crotchetRest(), crotchet())),
                LAST_OF_ONE_NOTE_LINE, new SongPlace(SECOND_LINE, 1)),
            new WalkCase("a repeat opening the next line ends it",
                List.of(List.of(crotchet()), List.of(repeatLeft(), crotchet())),
                LAST_OF_ONE_NOTE_LINE, null),
            new WalkCase("a repeat closing the line ends it",
                List.of(List.of(crotchet(), repeatRight()), List.of(crotchet())),
                LAST_OF_ONE_NOTE_LINE, null),
            new WalkCase("the end of the song ends it",
                List.of(List.of(crotchet())),
                LAST_OF_ONE_NOTE_LINE, null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nextSyllableSlotCases")
    void testTheNextSyllableSlotCrossesALineBreakAndStopsAtARepeat(WalkCase testCase) {
        assertLandsWhereExpected(testCase, (chain, start) -> start.nextSyllableSlot(AtRepeat.STOP));
    }

    static Stream<WalkCase> coveringOpenerCases() {
        return Stream.of(
            new WalkCase("a carrier on the next line is covered by the syllable that opened the melisma",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
                    List.of(carrier(Lyric.Carrier.End.CONTINUES), carrier(Lyric.Carrier.End.STOPS))),
                new SongPlace(SECOND_LINE, 1), LAST_OF_ONE_NOTE_LINE),
            new WalkCase("a note after the carrier that closes the melisma is covered by none",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
                    List.of(carrier(Lyric.Carrier.End.STOPS), crotchet())),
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

    private static final SongPlace SECOND_OF_SECOND_LINE = new SongPlace(SECOND_LINE, 1);

    /**
     * A syllable written on the first line's last note, and what the next syllable reads as.
     *
     * @param description       the case, as the test's display name
     * @param lines             the song's lines; the first line holds one bare note
     * @param syllableEnd       how the written syllable relates to the next one
     * @param successor         the next syllable
     * @param expectedSuccessor what the next syllable reads as afterwards
     */
    private record WriteCase(
        String description, List<List<StaffElement>> lines, SyllableEnd syllableEnd, SongPlace successor,
        Syllabic expectedSuccessor
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WriteCase> writeCases() {
        return Stream.of(
            new WriteCase("a syllable that continues makes the next line's first syllable continue the word",
                List.of(List.of(crotchet()), List.of(syllable(SYLLABLE, SyllableEnd.WORD_END))),
                SyllableEnd.CONTINUES, FIRST_OF_SECOND_LINE, Syllabic.END),
            new WriteCase("a syllable that ends its word makes the next line's first syllable begin one",
                List.of(List.of(crotchet()), List.of(syllable(SYLLABLE, SyllableEnd.WORD_END))),
                SyllableEnd.WORD_END, FIRST_OF_SECOND_LINE, Syllabic.SINGLE),
            new WriteCase("a repeat opening the next line leaves the syllable after it alone",
                List.of(List.of(crotchet()), List.of(repeatLeft(), syllable(SYLLABLE, SyllableEnd.WORD_END))),
                SyllableEnd.CONTINUES, SECOND_OF_SECOND_LINE, Syllabic.SINGLE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("writeCases")
    void testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord(WriteCase testCase) {
        var song = songOfLines(testCase.lines());
        var firstLine = song.getLine(0);
        var successor = testCase.successor();

        song.withModification(() -> firstLine.lyricChain(Song.Script.LATIN)
            .write(0, LyricWrite.syllable(SYLLABLE, testCase.syllableEnd())));

        assertThat(syllabicAt(song, successor)).isEqualTo(testCase.expectedSuccessor());
    }

    @Test
    void testAMelismaFromALinesLastNoteClosesOnTheNextLine() {
        var song = songOfLines(List.of(
            List.of(syllable(SYLLABLE, SyllableEnd.MELISMA)),
            List.of(crotchet())));
        var chain = song.getLine(0).lyricChain(Song.Script.LATIN);
        var stretch = chain.forwardStretch(LAST_OF_ONE_NOTE_LINE.in(song));

        assertThat(stretch).isNotNull();
        assertThat(stretch.next()).isEqualTo(FIRST_OF_SECOND_LINE.in(song));

        song.withModification(() -> chain.markMelismaCarrierRun(stretch));

        assertThat(extendAt(song.getLine(SECOND_LINE), 0)).isEqualTo(StoredLyric.Extend.STOP);
    }

    /**
     * A melisma extended back from the second line's first note onto the lyric before it.
     *
     * @param description    the case, as the test's display name
     * @param lines          the song's lines; the second line holds one bare note
     * @param back           the lyric the melisma extends from
     * @param expectedBack   what the lyric at {@code back} reads as afterwards
     */
    private record BackwardCase(
        String description, List<List<StaffElement>> lines, SongPlace back, Lyric expectedBack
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
                LAST_OF_ONE_NOTE_LINE,
                new Lyric.Syllable(Song.Script.LATIN, text(SYLLABLE), SyllableEnd.MELISMA)),
            new BackwardCase("a carrier that closed a melisma continues it",
                List.of(
                    List.of(syllable(SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.End.STOPS)),
                    List.of(crotchet())),
                new SongPlace(0, 1),
                new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.End.CONTINUES))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("backwardCases")
    void testAMelismaExtendedBackFromALinesFirstNoteRunsFromTheLyricOnTheLineBefore(BackwardCase testCase) {
        var song = songOfLines(testCase.lines());
        var secondLine = song.getLine(SECOND_LINE);
        var back = testCase.back();

        var chain = secondLine.lyricChain(Song.Script.LATIN);
        var stretch = chain.backwardStretch(FIRST_OF_SECOND_LINE.in(song));

        assertThat(stretch).isNotNull();

        song.withModification(() -> chain.buildBackwardChain(stretch));

        assertThat(song.getLine(back.lineIndex()).getElement(back.elementIndex()).getLyricForScript(Song.Script.LATIN))
            .isEqualTo(testCase.expectedBack());
        assertThat(extendAt(secondLine, 0)).as("the note the melisma closes on").isEqualTo(StoredLyric.Extend.STOP);
    }

    private static final SongPlace FIRST_NOTE = new SongPlace(0, 0);

    private static final SongPlace SECOND_NOTE = new SongPlace(0, 1);

    private static final Lyric MELISMA_START =
        new Lyric.Syllable(Song.Script.LATIN, text(SYLLABLE), SyllableEnd.MELISMA);

    /**
     * A melisma run on from one note of a one-line song, and the line's lyrics afterwards, in
     * the notation of {@link LyricNotes#notation(Line)}.
     */
    private record StretchCase(String description, List<StaffElement> elements, SongPlace from, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StretchCase> forwardStretchCases() {
        return Stream.of(
            new StretchCase("a melisma from a paired grace note stops on its host",
                List.of(pairedGrace(MELISMA_START), crotchet(), crotchet()),
                FIRST_NOTE, List.of("la_", "|", "")),
            new StretchCase("a melisma that reaches an empty paired grace note runs over it and stops on its host",
                List.of(syllable(SYLLABLE, SyllableEnd.MELISMA), pairedGrace(null), crotchet(), crotchet()),
                FIRST_NOTE, List.of("la_", "~", "|", "")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forwardStretchCases")
    void testAMelismaRunOnNeverStopsOnAPairedGraceNote(StretchCase testCase) {
        var song = songOfLines(testCase.elements());
        var chain = song.getLine(0).lyricChain(Song.Script.LATIN);
        var stretch = chain.forwardStretch(testCase.from().in(song));

        assertThat(stretch).isNotNull();

        song.withModification(() -> chain.markMelismaCarrierRun(stretch));

        assertThat(notation(song.getLine(0))).isEqualTo(testCase.expected());
    }

    @Test
    void testAMelismaExtendedBackOntoAPairedGraceNoteStopsOnItsHost() {
        var song = songOfLines(List.of(syllable(SYLLABLE, SyllableEnd.WORD_END), pairedGrace(null), crotchet()));
        var chain = song.getLine(0).lyricChain(Song.Script.LATIN);
        var stretch = chain.backwardStretch(SECOND_NOTE.in(song));

        assertThat(stretch).isNotNull();

        song.withModification(() -> chain.buildBackwardChain(stretch));

        assertThat(notation(song.getLine(0))).containsExactly("la_", "~", "|");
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

    @Test
    void testAPairedGraceNoteInsertedBeforeAMelismasStopLeavesNoStopOnTheGraceNote() {
        var song = songOfLines(List.of(
            syllable(SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.End.STOPS), crotchet()));
        var line = song.getLine(0);
        var graceIndex = SECOND_NOTE.elementIndex();

        song.withoutMutationTracking(() -> line.addElement(graceIndex, pairedGrace(null)));
        song.withModification(() -> line.repairNeighborsAfterUntrackedInsertion(graceIndex));

        assertThat(notation(line)).containsExactly("la", "", "", "");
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
