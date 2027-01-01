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

import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.LineStartNotation;
import songscribe.dom.Lyric;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricPosition;
import songscribe.dom.LyricWrite;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;
import songscribe.font.DocumentFont;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.NARROWER_LYRICS_FONT;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.WIDER_LYRICS_FONT;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fillers;
import static songscribe.layout.LineLayouts.fontsWithLyrics;
import static songscribe.layout.LineLayouts.legalLineWidths;
import static songscribe.layout.LineLayouts.narrowestSongToFit;
import static songscribe.layout.LineLayouts.overfullSong;
import static songscribe.layout.LineLayouts.songThatJustFits;

/**
 * The two promises of {@link LyricFitCalculator}. That of {@link LyricFitCalculator#judge}: a lyric edit is
 * refused exactly where a line that it changes fits before the edit and not after it, on the line of the
 * edit or on another line. That of {@link LyricFitCalculator#fontFits}: a lyrics font is refused exactly
 * when a line that fits with the lyrics font of the song does not fit with the new one.
 */
class LyricFitCalculatorTest extends UnitTest {

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /**
     * A lyric edit made on a note of the first line.
     *
     * @param newSong           builds the song before the edit, with a number of fillers at the end of the
     *                          line whose fit the edit can change
     * @param index             the note on the first line that the edit is made on
     * @param edit              the edit
     * @param measuredLineIndex the line whose fit the edit can change
     * @param refusal           the verdict when the edit fills that line, or null for an edit that is
     *                          never refused
     */
    private record LyricEditCase(
        String description, IntFunction<Song> newSong, int index, LyricEdit edit, int measuredLineIndex,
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
                fillerCount -> LineLayouts.songWithMelismaOntoNextLine(0, fillerCount),
                0, wordEdit(SHORT_SYLLABLE), 1, song -> new EditFitGate.Verdict.OtherLineFull()),
            new LyricEditCase("a longer syllable in the place of a short one",
                fillerCount -> songWithTwoWords(SHORT_SYLLABLE, fillerCount),
                0, wordEdit(LONG_SYLLABLE), 0, editedLineFull),
            new LyricEditCase("a longer syllable in front of a rest",
                LyricFitCalculatorTest::songWithWordsAroundARest,
                0, wordEdit(LONG_SYLLABLE), 0, editedLineFull),
            new LyricEditCase("a longer syllable behind a rest",
                LyricFitCalculatorTest::songWithWordsAroundARest,
                2, wordEdit(LONG_SYLLABLE), 0, editedLineFull),
            new LyricEditCase("a shorter syllable in the place of a long one",
                fillerCount -> songWithTwoWords(LONG_SYLLABLE, fillerCount),
                0, wordEdit(SHORT_SYLLABLE), 0, null),
            new LyricEditCase("the end of a melisma in the place of a syllable that starts a line, whose barline then goes",
                fillerCount -> LineStartNotation.song(
                    "*N=a N=b | *N=c N=d" + LineLayouts.fillerNotation(fillerCount)),
                3, new LyricEdit.ExtendMelismaBack(), 0, null));
    }

    private static LyricEdit wordEdit(String word) {
        return new LyricEdit.Write(new LyricWrite.Store(new Lyric.Syllable(text(word), SyllableEnd.WORD_END)));
    }

    /** One line: two notes, each with a word, then the fillers. */
    private static Song songWithTwoWords(String firstWord, int fillerCount) {
        return buildSong(line -> {
            line.append(syllable(firstWord, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            fillers(fillerCount).forEach(line::append);
        });
    }

    /** One line: a note with a short word, a rest, another such note, then the fillers. */
    private static Song songWithWordsAroundARest(int fillerCount) {
        return buildSong(line -> {
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            line.append(crotchetRest());
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            fillers(fillerCount).forEach(line::append);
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

    /** At the line width in force. */
    private static VerdictAt verdictOn(LyricEditCase testCase, int fillerCount) {
        var edit = testCase.edit();
        var refusal = testCase.refusal();
        var song = testCase.newSong().apply(fillerCount);
        var editedLine = song.getLine(0);
        var measuredLine = song.getLine(testCase.measuredLineIndex());
        var index = testCase.index();

        var verdict = LyricFitCalculator.judge(LyricPosition.at(editedLine, index), edit, LYRIC_MEASUREMENT);
        var fitsBefore = committedLineFits(measuredLine);
        song.withModification(() -> editedLine.lyricChain(Script.LATIN).commit(index, edit));

        return new VerdictAt(
            song.getLineWidthSs().value(), verdict, refusal == null ? null : refusal.apply(song), fitsBefore,
            committedLineFits(measuredLine));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricEditCases")
    void testALyricEditIsRefusedExactlyWhereItFillsALineThatFit(LyricEditCase testCase) {
        var refusal = testCase.refusal();
        var fillerCount = LineLayouts.fewestFillers(count -> {
            var verdict = verdictOn(testCase, count);

            return !verdict.fitsBefore() && !verdict.fitsAfter();
        });

        var verdicts = legalLineWidths(LINE_WIDTH_STEP_SS)
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> verdictOn(testCase, fillerCount)))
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

    private record LineFit(boolean withCurrentFont, boolean withNewFont) {}

    private static final LineFit OVERFLOWS_WITH_BOTH = new LineFit(false, false);

    private static final LineFit FITS_WITH_THE_CURRENT_FONT_ONLY = new LineFit(true, false);

    private static final LineFit FITS_WITH_THE_NEW_FONT_ONLY = new LineFit(false, true);

    private static final LineFit FITS_WITH_BOTH = new LineFit(true, true);

    /**
     * A change of the lyrics font of a song.
     *
     * @param script   the script that the lyrics are measured in
     * @param lineFits how each line of the song fits, in song order
     */
    private record LyricsFontCase(
        String description, Supplier<Song> newSong, DocumentFont currentFont, DocumentFont newFont, Script script,
        List<LineFit> lineFits, boolean refused) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricsFontCase> lyricsFontCases() {
        var narrowerMeasurement = LyricMeasurement.of(NARROWER_LYRICS_FONT.resolve(), Script.LATIN);

        return Stream.of(
            new LyricsFontCase("a wider font on a line that just fits the current one",
                () -> songThatJustFits(NARROWER_LYRICS_FONT),
                NARROWER_LYRICS_FONT, WIDER_LYRICS_FONT, Script.LATIN,
                List.of(FITS_WITH_THE_CURRENT_FONT_ONLY), true),
            new LyricsFontCase("a wider font on that line, measured in a script that it has no lyrics in",
                () -> songThatJustFits(NARROWER_LYRICS_FONT),
                NARROWER_LYRICS_FONT, WIDER_LYRICS_FONT, Script.BENGALI,
                List.of(FITS_WITH_BOTH), false),
            new LyricsFontCase("a wider font on a line that already overflows",
                () -> overfullSong(LineLayouts::songWithLongSyllable, 0, narrowerMeasurement),
                NARROWER_LYRICS_FONT, WIDER_LYRICS_FONT, Script.LATIN,
                List.of(OVERFLOWS_WITH_BOTH), false),
            new LyricsFontCase("a wider font on a line that already overflows, then a line that just fits the current one",
                () -> narrowestSongToFit(
                    LyricFitCalculatorTest::songWithALongerFirstLine, 1, narrowerMeasurement),
                NARROWER_LYRICS_FONT, WIDER_LYRICS_FONT, Script.LATIN,
                List.of(OVERFLOWS_WITH_BOTH, FITS_WITH_THE_CURRENT_FONT_ONLY), true),
            new LyricsFontCase("a wider font that the line just fits",
                () -> songThatJustFits(WIDER_LYRICS_FONT),
                NARROWER_LYRICS_FONT, WIDER_LYRICS_FONT, Script.LATIN,
                List.of(FITS_WITH_BOTH), false),
            new LyricsFontCase("a narrower font that a line which already overflows just fits",
                () -> songThatJustFits(NARROWER_LYRICS_FONT),
                WIDER_LYRICS_FONT, NARROWER_LYRICS_FONT, Script.LATIN,
                List.of(FITS_WITH_THE_NEW_FONT_ONLY), false));
    }

    /**
     * Two lines: the first has two notes that each sing a long syllable, and the second has one. The fillers
     * stand behind them on each line.
     */
    private static Song songWithALongerFirstLine(int fillerCount) {
        return buildSong(
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                fillers(fillerCount).forEach(line::append);
            },
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                fillers(fillerCount).forEach(line::append);
            });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricsFontCases")
    void testALyricsFontIsRefusedExactlyWhenItBreaksALineThatFits(LyricsFontCase testCase) {
        var song = testCase.newSong().get();
        var script = testCase.script();
        var newFont = testCase.newFont().resolve();
        var currentMeasurement = LyricMeasurement.of(testCase.currentFont().resolve(), script);
        var newMeasurement = LyricMeasurement.of(newFont, script);
        song.setFonts(fontsWithLyrics(testCase.currentFont()));

        assertThat(song.getLines())
            .as("how each line fits")
            .extracting(line -> new LineFit(
                LyricFitCalculator.lineFits(line, currentMeasurement),
                LyricFitCalculator.lineFits(line, newMeasurement)))
            .containsExactlyElementsOf(testCase.lineFits());

        assertThat(LyricFitCalculator.fontFits(song, script, newFont)).isEqualTo(!testCase.refused());
    }
}
