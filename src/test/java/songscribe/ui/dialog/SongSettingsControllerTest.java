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

import org.junit.jupiter.api.Test;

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
import songscribe.layout.LyricMeasurement;
import songscribe.layout.LyricRenderMetrics;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

/**
 * {@link SongSettingsController}: the lyrics font must not break a line that fits, and an OK is
 * one undo step, or none when it changes nothing, and it keeps the stated name of a font that is
 * not installed.
 */
class SongSettingsControllerTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final int WIDER_LYRICS_FONT_SIZE = 2 * LYRICS_FONT_SIZE;

    private static final String LONG_SYLLABLE = "Supercalifragilisticexpialidocious";

    private static final String OTHER_TITLE = "Another Title";

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;

    private static final String UNINSTALLED_FONT_NAME = "SongScribeTestFontThatNoSystemHas-Regular";

    @Test
    void testAnOkThatChoosesNoFontKeepsTheStatedNameOfAFontThatIsNotInstalled() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(new DocumentFont(UNINSTALLED_FONT_NAME, new FontSize(LYRICS_FONT_SIZE)));
        var controller = controllerFor(song, fonts);
        var ops = controller.ops();
        var shown = ops.read().get();

        ops.commit().apply(new SongSettingsOutput(shown.metadata(), shown.fonts()));

        assertThat(song.getFonts()).isEqualTo(fonts);
    }

    @Test
    void testAWiderLyricsFontThatPushesAFittingLinePastTheMarginIsRefused() {
        var song = narrowestSongToFit(
            SongSettingsControllerTest::songWithLongSyllable, 0, measurementFor(lyricsFont()));

        assertThat(fits(song.getLine(0), widerLyricsFont()))
            .as("the wider font overflows where the current one just fits")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(lyricsFont()));
        var result = controller.ops().validate().apply(outputWithLyrics(song, widerLyricsFont()));

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotRefuseAFontChange() {
        var song = atLineWidth(NARROWEST_LINE_WIDTH_SS, SongSettingsControllerTest::songWithLongSyllable);

        assertThat(fits(song.getLine(0), lyricsFont()))
            .as("the line overflows with the current font")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(lyricsFont()));
        var result = controller.ops().validate().apply(outputWithLyrics(song, widerLyricsFont()));

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotHideALineThatTheWiderFontBreaks() {
        var song = narrowestSongToFit(() -> SongFactory.buildSong(
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END))
        ), 1, measurementFor(lyricsFont()));
        var overflowingLine = song.getLine(0);
        var fittingLine = song.getLine(1);

        assertThat(fits(overflowingLine, lyricsFont()))
            .as("the first line overflows with the current font")
            .isFalse();
        assertThat(fits(fittingLine, widerLyricsFont()))
            .as("the wider font breaks the second line")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(lyricsFont()));
        var result = controller.ops().validate().apply(outputWithLyrics(song, widerLyricsFont()));

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void testAnOkThatChangesNothingAddsNoUndoStepAndLeavesTheDocumentClean() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(lyricsFont());
        var controller = controllerFor(song, fonts);

        try (var undo = new SongUndo(song)) {
            controller.ops().commit().apply(new SongSettingsOutput(song.getMetadata(), fonts));

            assertThat(undo.history().canUndo()).as("an undo step").isFalse();
            assertThat(undo.history().isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testAnOkThatChangesTheMetadataAndAFontIsOneUndoStepThatOneUndoTakesBack() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(lyricsFont());
        var controller = controllerFor(song, fonts);
        var metadataBefore = song.getMetadata();

        try (var undo = new SongUndo(song)) {
            controller.ops().commit().apply(new SongSettingsOutput(
                SongMetadataFactory.withTitle(metadataBefore, OTHER_TITLE),
                fontsWithLyrics(widerLyricsFont())));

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
        return new DocumentFont(DocumentFonts.defaultFont(FontKey.LYRICS).psName(), new FontSize(size));
    }

    private static DocumentFonts fontsWithLyrics(DocumentFont lyricsFont) {
        return DocumentFonts.defaultFonts().withFont(FontKey.LYRICS, lyricsFont);
    }

    private static SongSettingsOutput outputWithLyrics(Song song, DocumentFont lyricsFont) {
        return new SongSettingsOutput(song.getMetadata(), fontsWithLyrics(lyricsFont));
    }

    private static LyricMeasurement measurementFor(DocumentFont lyricsFont) {
        return new LyricMeasurement(LyricRenderMetrics.forFont(lyricsFont.resolve()), Script.LATIN);
    }

    private static boolean fits(Line line, DocumentFont lyricsFont) {
        return LyricEditFitCalculator.lineFits(line, measurementFor(lyricsFont));
    }
}
