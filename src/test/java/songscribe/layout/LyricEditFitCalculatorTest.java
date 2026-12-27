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

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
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
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.STAFF_RIGHT_MARGIN_SS;
import static songscribe.layout.LineLayouts.committedLineFits;

/**
 * {@link LyricEditFitCalculator#judge}'s promise: a lyric edit is refused exactly where a line that it
 * changes fits before the edit and not after it, on the line of the edit or on another line.
 */
class LyricEditFitCalculatorTest extends UnitTest {

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /**
     * A lyric edit made on a note of the first line.
     *
     * @param newSong           builds the song before the edit
     * @param index             the note on the first line that the edit is made on
     * @param edit              the edit
     * @param measuredLineIndex the line whose fit the edit can change
     * @param refusal           the verdict when the edit fills that line, or null for an edit that is
     *                          never refused
     */
    private record LyricEditCase(
        String description, Supplier<Song> newSong, int index, LyricEdit edit, int measuredLineIndex,
        @Nullable Function<Song, EditFitGate.Verdict> refusal) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricEditCase> lyricEditCases() {
        Function<Song, EditFitGate.Verdict> editedLineFull =
            song -> new EditFitGate.Verdict.EditedLineFull(song.getLine(0));

        return Stream.of(
            new LyricEditCase("a syllable on a note inside a melisma",
                LineLayouts::songWithMelisma,
                1, wordEdit(SHORT_SYLLABLE), 0, editedLineFull),
            new LyricEditCase("a syllable in the place of the start of a melisma that runs onto the next line",
                LineLayouts::songWithMelismaOntoNextLine,
                0, wordEdit(SHORT_SYLLABLE), 1, song -> new EditFitGate.Verdict.OtherLineFull()),
            new LyricEditCase("a longer syllable in the place of a short one",
                () -> songWithTwoWords(SHORT_SYLLABLE),
                0, wordEdit(LONG_SYLLABLE), 0, editedLineFull),
            new LyricEditCase("a shorter syllable in the place of a long one",
                () -> songWithTwoWords(LONG_SYLLABLE),
                0, wordEdit(SHORT_SYLLABLE), 0, null));
    }

    private static LyricEdit wordEdit(String word) {
        return new LyricEdit.Write(new LyricWrite.Store(new Lyric.Syllable(text(word), SyllableEnd.WORD_END)));
    }

    /** One line of two notes, each with a word. */
    private static Song songWithTwoWords(String firstWord) {
        return buildSong(line -> {
            line.append(syllable(firstWord, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    /**
     * @param refusal    the verdict that a filled line gives, or null for an edit that is never refused
     * @param fitsBefore whether the measured line fits before the edit
     * @param fitsAfter  whether it fits once the edit is made
     */
    private record VerdictAt(
        double lineWidthSs, EditFitGate.Verdict verdict, EditFitGate.@Nullable Verdict refusal, boolean fitsBefore,
        boolean fitsAfter) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricEditCases")
    void testALyricEditIsRefusedExactlyWhereItFillsALineThatFit(LyricEditCase testCase) {
        var edit = testCase.edit();
        var refusal = testCase.refusal();

        var verdicts = lineWidths(LINE_WIDTH_STEP_SS, STAFF_RIGHT_MARGIN_SS, LINE_WIDTH_STEP_SS)
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> {
                var song = testCase.newSong().get();
                var editedLine = song.getLine(0);
                var measuredLine = song.getLine(testCase.measuredLineIndex());
                var index = testCase.index();

                var verdict = LyricEditFitCalculator.judge(
                    LyricPosition.at(editedLine, index), edit, LYRIC_MEASUREMENT);
                var fitsBefore = committedLineFits(measuredLine);
                song.withModification(() -> editedLine.lyricChain(Script.LATIN).commit(index, edit));

                return new VerdictAt(
                    lineWidthSs, verdict, refusal == null ? null : refusal.apply(song), fitsBefore,
                    committedLineFits(measuredLine));
            }))
            .toList();

        assertThat(verdicts).allSatisfy(verdict -> {
            var filledRefusal = verdict.fitsBefore() && !verdict.fitsAfter() ? verdict.refusal() : null;

            assertThat(verdict.verdict())
                .as("at a line width of %s ss", verdict.lineWidthSs())
                .isEqualTo(filledRefusal == null ? new EditFitGate.Verdict.Fits() : filledRefusal);
        });
        assertThat(verdicts)
            .as("the widths measured include a line too long before the edit and one with room after it")
            .anySatisfy(verdict -> assertThat(verdict.fitsBefore()).isFalse())
            .anySatisfy(verdict -> assertThat(verdict.fitsAfter()).isTrue());

        if (refusal == null) {
            assertThat(verdicts)
                .as("the widths measured include a line still too long after the edit")
                .anySatisfy(verdict -> assertThat(verdict.fitsAfter()).isFalse());
        } else {
            assertThat(verdicts)
                .as("the widths measured include one that the edit fills")
                .anySatisfy(verdict -> assertThat(verdict.fitsBefore() && !verdict.fitsAfter()).isTrue());
        }
    }
}
