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

package songscribe.layout;

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Lyric;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricPosition;
import songscribe.dom.LyricWrite;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.STAFF_RIGHT_MARGIN_SS;
import static songscribe.layout.LineLayouts.committedLineFits;

/**
 * {@link LyricEditFitCalculator#judge}'s promise: a lyric edit is refused exactly where a line that it
 * changes fits before the edit and not after it, on the line of the edit or on another line.
 */
class LyricEditFitCalculatorTest extends UnitTest {

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /** Wide enough to reach back past the note in front of it. */
    private static final String LONG_SYLLABLE = "supercalifragilistic";

    private static final String SHORT_SYLLABLE = "a";

    /**
     * A word-final syllable written on a note of the first line, which ends a melisma, so that a note
     * in front of a long syllable misses one.
     *
     * @param newSong          builds the song before the edit
     * @param index            the note on the first line that gets the syllable
     * @param widenedLineIndex the line with the long syllable
     * @param refusal          the verdict when that line has no room
     */
    private record MelismaCase(
        String description, Supplier<Song> newSong, int index, int widenedLineIndex, EditFitGate.Verdict refusal) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MelismaCase> melismaCases() {
        return Stream.of(
            new MelismaCase("a syllable on a note inside a melisma",
                () -> buildSong(line -> {
                    line.append(syllable(SHORT_SYLLABLE, SyllableEnd.MELISMA));
                    line.append(carrier(Lyric.Carrier.Kind.MELISMA));
                    line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
                    line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                }),
                1, 0, EditFitGate.Verdict.EDITED_LINE_FULL),
            new MelismaCase("a syllable in the place of the start of a melisma that runs onto the next line",
                () -> buildSong(
                    line -> line.append(syllable(SHORT_SYLLABLE, SyllableEnd.MELISMA)),
                    line -> {
                        line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
                        line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                    }),
                0, 1, EditFitGate.Verdict.OTHER_LINE_FULL));
    }

    /**
     * @param fitsBefore whether the widened line fits before the edit
     * @param fitsAfter  whether it fits once the edit is made
     */
    private record VerdictAt(
        double lineWidthSs, EditFitGate.Verdict verdict, boolean fitsBefore, boolean fitsAfter) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("melismaCases")
    void testASyllableThatEndsAMelismaIsRefusedExactlyWhereItFillsALineThatFit(MelismaCase testCase) {
        var edit = new LyricEdit.Write(
            new LyricWrite.Store(new Lyric.Syllable(text(SHORT_SYLLABLE), SyllableEnd.WORD_END)));

        var verdicts = lineWidths(LINE_WIDTH_STEP_SS, STAFF_RIGHT_MARGIN_SS, LINE_WIDTH_STEP_SS)
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> {
                var song = testCase.newSong().get();
                var editedLine = song.getLine(0);
                var widenedLine = song.getLine(testCase.widenedLineIndex());
                var index = testCase.index();

                var verdict = LyricEditFitCalculator.judge(
                    LyricPosition.at(editedLine, index), edit, LYRIC_MEASUREMENT);
                var fitsBefore = committedLineFits(widenedLine);
                song.withModification(() -> editedLine.lyricChain(Script.LATIN).commit(index, edit));

                return new VerdictAt(lineWidthSs, verdict, fitsBefore, committedLineFits(widenedLine));
            }))
            .toList();

        assertThat(verdicts).allSatisfy(verdict ->
            assertThat(verdict.verdict())
                .as("at a line width of %s ss", verdict.lineWidthSs())
                .isEqualTo(verdict.fitsBefore() && !verdict.fitsAfter()
                    ? testCase.refusal()
                    : EditFitGate.Verdict.FITS));
        assertThat(verdicts)
            .as("the widths measured include a line too long before the edit, one that the edit fills, and one with room")
            .anySatisfy(verdict -> assertThat(verdict.fitsBefore()).isFalse())
            .anySatisfy(verdict -> assertThat(verdict.fitsBefore() && !verdict.fitsAfter()).isTrue())
            .anySatisfy(verdict -> assertThat(verdict.fitsAfter()).isTrue());
    }
}
