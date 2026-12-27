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

package songscribe.ui.dialog;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongMetadataFactory;
import songscribe.dom.SyllableEnd;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.layout.LyricEditFitCalculator;
import songscribe.layout.LyricFontMetrics;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

/**
 * {@link SongSettingsController}: the lyrics font must not break a line that fits, and an OK is
 * one undo step, or none when it changes nothing.
 */
class SongSettingsControllerTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final int WIDER_LYRICS_FONT_SIZE = 2 * LYRICS_FONT_SIZE;

    private static final String LONG_SYLLABLE = "Supercalifragilisticexpialidocious";

    private static final String OTHER_TITLE = "Another Title";

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;

    /** Whether a line fits with {@link #lyricsFont()} and with {@link #widerLyricsFont()}. */
    private record LineFit(boolean withCurrentFont, boolean withWiderFont) {

        static LineFit of(Line line) {
            return new LineFit(fits(line, lyricsFont()), fits(line, widerLyricsFont()));
        }
    }

    private static final LineFit OVERFLOWS_WITH_BOTH = new LineFit(false, false);

    private static final LineFit FITS_WITH_THE_CURRENT_FONT_ONLY = new LineFit(true, false);

    private static final LineFit FITS_WITH_BOTH = new LineFit(true, true);

    /**
     * @param lineFits how each line of the song fits, in song order
     * @param refused  whether a change to {@link #widerLyricsFont()} is refused
     */
    private record LyricsFontCase(String description, Supplier<Song> song, List<LineFit> lineFits, boolean refused) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricsFontCase> lyricsFontCases() {
        return Stream.of(
            new LyricsFontCase("a line that just fits the current font",
                () -> narrowestSongToFit(
                    SongSettingsControllerTest::songWithLongSyllable, 0, measurementFor(lyricsFont())),
                List.of(FITS_WITH_THE_CURRENT_FONT_ONLY), true),
            new LyricsFontCase("a line that already overflows",
                () -> atLineWidth(NARROWEST_LINE_WIDTH_SS, SongSettingsControllerTest::songWithLongSyllable),
                List.of(OVERFLOWS_WITH_BOTH), false),
            new LyricsFontCase("a line that already overflows, then a line that just fits the current font",
                () -> narrowestSongToFit(
                    SongSettingsControllerTest::songWithALongerFirstLine, 1, measurementFor(lyricsFont())),
                List.of(OVERFLOWS_WITH_BOTH, FITS_WITH_THE_CURRENT_FONT_ONLY), true),
            new LyricsFontCase("a line that just fits the wider font",
                SongSettingsControllerTest::songThatFitsTheWiderFont,
                List.of(FITS_WITH_BOTH), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricsFontCases")
    void testALyricsFontIsRefusedExactlyWhenItBreaksALineThatFits(LyricsFontCase testCase) {
        var song = testCase.song().get();

        assertThat(IntStream.range(0, song.lineCount()).mapToObj(song::getLine).map(LineFit::of))
            .as("how each line fits")
            .containsExactlyElementsOf(testCase.lineFits());

        var controller = controllerFor(song, fontsWithLyrics(lyricsFont()));
        var outcome = controller.ops().submit().apply(outputWithLyrics(song, widerLyricsFont()));

        if (testCase.refused()) {
            assertThat(outcome).isInstanceOf(ValidationFailure.class);
        } else {
            assertThat(outcome).isEqualTo(AfterCommit.CLOSE);
        }
    }

    @Test
    void testAnOkThatChangesNothingAddsNoUndoStepAndLeavesTheDocumentClean() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(lyricsFont());
        var controller = controllerFor(song, fonts);

        try (var undo = new SongUndo(song)) {
            var outcome = controller.ops().submit().apply(new SongSettingsOutput(song.getMetadata(), fonts));

            assertThat(outcome).as("the outcome of the OK").isEqualTo(AfterCommit.CLOSE);
            assertThat(undo.history().canUndo()).as("an undo step").isFalse();
            assertThat(undo.history().isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testAnOkThatChangesTheMetadataAndAFontIsOneUndoStepThatOneUndoTakesBack() {
        var song = songThatFitsTheWiderFont();
        var fonts = fontsWithLyrics(lyricsFont());
        var controller = controllerFor(song, fonts);
        var metadataBefore = song.getMetadata();

        try (var undo = new SongUndo(song)) {
            var outcome = controller.ops().submit().apply(new SongSettingsOutput(
                SongMetadataFactory.withTitle(metadataBefore, OTHER_TITLE),
                fontsWithLyrics(widerLyricsFont())));

            assertThat(outcome).as("the outcome of the OK").isEqualTo(AfterCommit.CLOSE);
            assertThat(undo.history().canUndo()).as("an undo step after the OK").isTrue();
            assertThat(song.getMetadata().title().text()).as("the title after the OK").isEqualTo(OTHER_TITLE);
            assertThat(song.getFonts()).as("the fonts after the OK").isEqualTo(fontsWithLyrics(widerLyricsFont()));

            undo.history().undo();

            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
            assertThat(song.getMetadata()).as("the metadata after one undo").isEqualTo(metadataBefore);
            assertThat(song.getFonts()).as("the fonts after one undo").isEqualTo(fonts);
        }
    }

    /**
     * @return a song of one line whose only note sings a long syllable
     */
    private static Song songWithLongSyllable() {
        return SongFactory.buildSong(line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)));
    }

    /**
     * @return {@link #songWithLongSyllable()} at the narrowest line width that fits {@link #widerLyricsFont()}
     */
    private static Song songThatFitsTheWiderFont() {
        return narrowestSongToFit(
            SongSettingsControllerTest::songWithLongSyllable, 0, measurementFor(widerLyricsFont()));
    }

    /**
     * @return a song of two lines, the first with two notes that each sing a long syllable, and the
     *     second with one
     */
    private static Song songWithALongerFirstLine() {
        return SongFactory.buildSong(
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)));
    }

    private static SongSettingsController controllerFor(Song song, DocumentFonts fonts) {
        song.setFonts(fonts);

        var env = MockEnvHelper.setupMockEnv();
        when(env.score().getSong()).thenReturn(song);

        return new SongSettingsController(env.frame());
    }

    private static DocumentFont lyricsFont() {
        return lyricsFontAt(LYRICS_FONT_SIZE);
    }

    private static DocumentFont widerLyricsFont() {
        return lyricsFontAt(WIDER_LYRICS_FONT_SIZE);
    }

    private static DocumentFont lyricsFontAt(int size) {
        return new DocumentFont(FontKey.LYRICS.builtInFont().psName(), new FontSize(size));
    }

    private static DocumentFonts fontsWithLyrics(DocumentFont lyricsFont) {
        return DocumentFonts.defaultFonts().withFont(FontKey.LYRICS, lyricsFont);
    }

    private static SongSettingsOutput outputWithLyrics(Song song, DocumentFont lyricsFont) {
        return new SongSettingsOutput(song.getMetadata(), fontsWithLyrics(lyricsFont));
    }

    private static LyricMeasurement measurementFor(DocumentFont lyricsFont) {
        return new LyricMeasurement(LyricFontMetrics.forFont(lyricsFont.resolve()), Script.LATIN);
    }

    private static boolean fits(Line line, DocumentFont lyricsFont) {
        return LyricEditFitCalculator.lineFits(line, measurementFor(lyricsFont));
    }
}
