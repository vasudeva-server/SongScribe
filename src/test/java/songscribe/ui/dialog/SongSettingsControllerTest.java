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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongMetadataFactory;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Tempo;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.layout.LyricEditFitCalculator;
import songscribe.layout.LyricRenderMetrics;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.SongFactory.setLineWidth;

/**
 * {@link SongSettingsController}: the lyrics font must not break a line that fits, and an OK is
 * one undo step, or none when it changes nothing.
 *
 * <p>The fonts' share of the undo step is not checked: the score view that takes them is a mock.
 */
class SongSettingsControllerTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final int WIDER_LYRICS_FONT_SIZE = 2 * LYRICS_FONT_SIZE;

    private static final String LONG_SYLLABLE = "Supercalifragilisticexpialidocious";

    private static final String OTHER_TITLE = "Another Title";

    private static final int TEMPO_STEP = 10;

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;

    private static final double WIDEST_LINE_WIDTH_SS = 400.0;

    private static final Font LYRICS_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE);

    private static final Font WIDER_LYRICS_FONT = LYRICS_FONT.deriveFont((float) WIDER_LYRICS_FONT_SIZE);

    /**
     * The controller posts the tempo and the metadata to every song on the bus, so a song an
     * earlier test built would take them too.
     */
    private final List<Song> builtSongs = new ArrayList<>();

    @AfterEach
    void disposeBuiltSongs() {
        builtSongs.forEach(Song::dispose);
        builtSongs.clear();
    }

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

        var controller = controllerFor(song, fontsWithLyrics(WIDER_LYRICS_FONT));
        var result = controller.ops().validate().apply(outputWithLyrics(song, LYRICS_FONT));

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void testAnOkThatChangesNothingAddsNoUndoStepAndLeavesTheDocumentClean() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(LYRICS_FONT);
        var controller = controllerFor(song, fonts);

        try (var undo = new SongUndo(song)) {
            controller.ops().commit().accept(new SongSettingsOutput(song.getMetadata(), fonts, song.getTempo()));

            assertThat(undo.changes()).as("the song changes").isEmpty();
            assertThat(song.isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testAnOkThatChangesTheTempoAndTheMetadataIsOneUndoStepThatOneUndoTakesBack() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(LYRICS_FONT);
        var controller = controllerFor(song, fonts);
        var metadataBefore = song.getMetadata();
        var tempoBefore = song.getTempo();
        var otherTempo = new Tempo(
            tempoBefore.beat(),
            new BeatsPerMinute(tempoBefore.beatsPerMinute().value() + TEMPO_STEP),
            tempoBefore.marking()
        );

        try (var undo = new SongUndo(song)) {
            controller.ops().commit().accept(new SongSettingsOutput(
                SongMetadataFactory.withTitle(metadataBefore, OTHER_TITLE), fonts, otherTempo));

            assertThat(undo.changes()).as("the OK's song changes").hasSize(1);
            assertThat(song.getMetadata().title()).as("the title after the OK").isEqualTo(OTHER_TITLE);
            assertThat(song.getTempo()).as("the tempo after the OK").isEqualTo(otherTempo);

            undo.undo();

            assertThat(song.getMetadata()).as("the metadata after one undo").isEqualTo(metadataBefore);
            assertThat(song.getTempo()).as("the tempo after one undo").isEqualTo(tempoBefore);
        }
    }

    /**
     * Built in the test, not in a static field: a Song subscribes to the class's message bus,
     * which UnitTest installs in @BeforeAll, after the class initializer has run.
     *
     * @return a song of one line whose only note sings a long syllable
     */
    private Song songWithLongSyllable() {
        var song = SongFactory.buildSong(line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)));
        builtSongs.add(song);

        return song;
    }

    private static SongSettingsController controllerFor(Song song, DocumentFonts fonts) {
        var env = MockEnvHelper.setupMockEnv();
        when(env.score().getSong()).thenReturn(song);
        when(env.score().getDocumentFonts()).thenReturn(fonts);

        return new SongSettingsController(env.frame());
    }

    private static DocumentFonts fontsWithLyrics(Font lyricsFont) {
        var fonts = DocumentFonts.defaultFonts();
        fonts.setFont(FontKey.LYRICS, lyricsFont);

        return fonts;
    }

    private static SongSettingsOutput outputWithLyrics(Song song, Font lyricsFont) {
        return new SongSettingsOutput(song.getMetadata(), fontsWithLyrics(lyricsFont), song.getTempo());
    }

    private static boolean fitsAt(Song song, Font lyricsFont, double lineWidthSs) {
        return LyricEditFitCalculator.lineFits(song.getLine(0), LyricRenderMetrics.forFont(lyricsFont), lineWidthSs);
    }
}
