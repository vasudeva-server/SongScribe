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

import java.awt.Font;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongMetadataFactory;
import songscribe.dom.SyllableEnd;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.layout.LyricEditFitCalculator;
import songscribe.layout.LyricMeasurement;
import songscribe.layout.LyricRenderMetrics;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.lineWidths;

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

    private static final double WIDEST_LINE_WIDTH_SS = 400.0;

    private static final Font LYRICS_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE);

    private static final Font WIDER_LYRICS_FONT = LYRICS_FONT.deriveFont((float) WIDER_LYRICS_FONT_SIZE);

    @Test
    void testAWiderLyricsFontThatPushesAFittingLinePastTheMarginIsRefused() {
        var song = narrowestSongThatFits(SongSettingsControllerTest::songWithLongSyllable, 0);

        assertThat(fits(song.getLine(0), WIDER_LYRICS_FONT))
            .as("the wider font overflows where the current one just fits")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotRefuseAFontChange() {
        var song = atLineWidth(NARROWEST_LINE_WIDTH_SS, SongSettingsControllerTest::songWithLongSyllable);

        assertThat(fits(song.getLine(0), LYRICS_FONT))
            .as("the line overflows with the current font")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotHideALineThatTheWiderFontBreaks() {
        var song = narrowestSongThatFits(() -> SongFactory.buildSong(
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END))
        ), 1);
        var overflowingLine = song.getLine(0);
        var fittingLine = song.getLine(1);

        assertThat(fits(overflowingLine, LYRICS_FONT))
            .as("the first line overflows with the current font")
            .isFalse();
        assertThat(fits(fittingLine, WIDER_LYRICS_FONT))
            .as("the wider font breaks the second line")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void testAnOkThatChangesNothingAddsNoUndoStepAndLeavesTheDocumentClean() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(LYRICS_FONT);
        var controller = controllerFor(song, fonts);

        try (var undo = new SongUndo()) {
            controller.ops().commit().apply(new SongSettingsOutput(song.getMetadata(), fonts));

            assertThat(undo.edits()).as("the edits").isEmpty();
            assertThat(undo.history().isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testAnOkThatChangesTheMetadataAndAFontIsOneUndoStepThatOneUndoTakesBack() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(LYRICS_FONT);
        var controller = controllerFor(song, fonts);
        var metadataBefore = song.getMetadata();

        try (var undo = new SongUndo()) {
            controller.ops().commit().apply(new SongSettingsOutput(
                SongMetadataFactory.withTitle(metadataBefore, OTHER_TITLE),
                fontsWithLyrics(WIDER_LYRICS_FONT)));

            assertThat(undo.edits()).as("the edits").hasSize(1);
            assertThat(song.getMetadata().title().text()).as("the title after the OK").isEqualTo(OTHER_TITLE);
            assertThat(song.getFonts()).as("the fonts after the OK").isEqualTo(fontsWithLyrics(WIDER_LYRICS_FONT));

            undo.history().undo();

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

    private static DocumentFonts fontsWithLyrics(Font lyricsFont) {
        return DocumentFonts.defaultFonts().withFont(FontKey.LYRICS, lyricsFont);
    }

    private static SongSettingsOutput outputWithLyrics(Song song, Font lyricsFont) {
        return new SongSettingsOutput(song.getMetadata(), fontsWithLyrics(lyricsFont));
    }

    /**
     * @param build     builds the song, at the line width in force
     * @param lineIndex the line that has to fit in {@link #LYRICS_FONT}
     * @return the song {@code build} answers at the narrowest line width at which that line fits
     */
    private static Song narrowestSongThatFits(Supplier<Song> build, int lineIndex) {
        var widths = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS).iterator();

        while (widths.hasNext()) {
            var song = atLineWidth(widths.nextDouble(), build);

            if (fits(song.getLine(lineIndex), LYRICS_FONT)) {
                return song;
            }
        }

        throw new AssertionError("none of the line widths holds the line");
    }

    private static boolean fits(Line line, Font lyricsFont) {
        return LyricEditFitCalculator.lineFits(
            line, new LyricMeasurement(LyricRenderMetrics.forFont(lyricsFont), Script.LATIN));
    }
}
