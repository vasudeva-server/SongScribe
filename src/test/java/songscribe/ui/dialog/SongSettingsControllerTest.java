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
import java.util.function.Function;
import java.util.stream.Collectors;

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
import songscribe.ui.dialog.SongSettingsOutput.EditedFonts;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.SongFactory.setLineWidth;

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
        var song = songWithLongSyllable();
        var lineWidthSs = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS)
            .filter(width -> fitsAt(song, LYRICS_FONT, width))
            .findFirst()
            .orElseThrow();
        setLineWidth(song, lineWidthSs);

        assertThat(fitsAt(song, WIDER_LYRICS_FONT, lineWidthSs))
            .as("the wider font overflows where the current one just fits")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotRefuseAFontChange() {
        var song = songWithLongSyllable();
        setLineWidth(song, NARROWEST_LINE_WIDTH_SS);

        assertThat(fitsAt(song, LYRICS_FONT, NARROWEST_LINE_WIDTH_SS))
            .as("the line overflows with the current font")
            .isFalse();

        var controller = controllerFor(song, fontsWithLyrics(LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void testALineThatAlreadyOverflowsDoesNotHideALineThatTheWiderFontBreaks() {
        var song = SongFactory.buildSong(
            line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END))
        );
        var overflowingLine = song.getLine(0);
        var fittingLine = song.getLine(1);
        var lineWidthSs = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS)
            .filter(width -> fitsAt(fittingLine, LYRICS_FONT, width))
            .findFirst()
            .orElseThrow();
        setLineWidth(song, lineWidthSs);

        assertThat(fitsAt(overflowingLine, LYRICS_FONT, lineWidthSs))
            .as("the first line overflows with the current font")
            .isFalse();
        assertThat(fitsAt(fittingLine, WIDER_LYRICS_FONT, lineWidthSs))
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
            controller.ops().commit().apply(new SongSettingsOutput(song.getMetadata(), editedFontsOf(fonts)));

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
                editedFontsOf(fontsWithLyrics(WIDER_LYRICS_FONT))));

            assertThat(undo.edits()).as("the edits").hasSize(1);
            assertThat(song.getMetadata().title()).as("the title after the OK").isEqualTo(OTHER_TITLE);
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
        song.withoutMutationTracking(() -> song.setFonts(fonts));

        var env = MockEnvHelper.setupMockEnv();
        when(env.score().getSong()).thenReturn(song);

        return new SongSettingsController(env.frame());
    }

    private static DocumentFonts fontsWithLyrics(Font lyricsFont) {
        var fonts = DocumentFonts.defaultFonts();
        fonts.setFont(FontKey.LYRICS, lyricsFont);

        return fonts;
    }

    private static SongSettingsOutput outputWithLyrics(Song song, Font lyricsFont) {
        return new SongSettingsOutput(song.getMetadata(), editedFontsOf(fontsWithLyrics(lyricsFont)));
    }

    private static EditedFonts editedFontsOf(DocumentFonts fonts) {
        return new EditedFonts(
            EditedFonts.ROLES.stream().collect(Collectors.toMap(Function.identity(), fonts::getFont)));
    }

    private static boolean fitsAt(Song song, Font lyricsFont, double lineWidthSs) {
        return fitsAt(song.getLine(0), lyricsFont, lineWidthSs);
    }

    private static boolean fitsAt(Line line, Font lyricsFont, double lineWidthSs) {
        return LyricEditFitCalculator.lineFits(
            line, new LyricMeasurement(LyricRenderMetrics.forFont(lyricsFont), Script.LATIN), lineWidthSs);
    }
}
