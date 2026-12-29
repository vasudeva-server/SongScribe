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
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongMetadataFactory;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.layout.LyricFitCalculator;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.layout.LineLayouts.NARROWER_LYRICS_FONT;
import static songscribe.layout.LineLayouts.WIDER_LYRICS_FONT;
import static songscribe.layout.LineLayouts.fontsWithLyrics;
import static songscribe.layout.LineLayouts.songThatJustFits;
import static songscribe.layout.LineLayouts.songWithLongSyllable;

/**
 * {@link SongSettingsController}: an OK is refused when {@link LyricFitCalculator#fontFits} refuses the
 * lyrics font, and an OK is one undo step, or none when it changes nothing.
 */
class SongSettingsControllerTest extends UnitTest {

    private static final String OTHER_TITLE = "Another Title";

    @Test
    void testAnOkWithALyricsFontThatBreaksALineThatFitsIsRefused() {
        var song = songThatJustFits(NARROWER_LYRICS_FONT);
        var controller = controllerFor(song, fontsWithLyrics(NARROWER_LYRICS_FONT));

        var outcome = controller.ops().submit().apply(settingsWithLyrics(song, WIDER_LYRICS_FONT));

        assertThat(outcome).isInstanceOf(ValidationFailure.class);
    }

    @Test
    void testAnOkThatChangesNothingAddsNoUndoStepAndLeavesTheDocumentClean() {
        var song = songWithLongSyllable();
        var fonts = fontsWithLyrics(NARROWER_LYRICS_FONT);
        var controller = controllerFor(song, fonts);

        try (var undo = new SongUndo(song, messageCenter)) {
            var outcome = controller.ops().submit().apply(new SongSettings(song.getMetadata(), fonts));

            assertThat(outcome).as("the outcome of the OK").isEqualTo(AfterCommit.CLOSE);
            assertThat(undo.history().canUndo()).as("an undo step").isFalse();
            assertThat(undo.history().isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testAnOkThatChangesTheMetadataAndAFontIsOneUndoStepThatOneUndoTakesBack() {
        var song = songThatJustFits(WIDER_LYRICS_FONT);
        var fonts = fontsWithLyrics(NARROWER_LYRICS_FONT);
        var controller = controllerFor(song, fonts);
        var metadataBefore = song.getMetadata();

        try (var undo = new SongUndo(song, messageCenter)) {
            var outcome = controller.ops().submit().apply(new SongSettings(
                SongMetadataFactory.withTitle(metadataBefore, OTHER_TITLE),
                fontsWithLyrics(WIDER_LYRICS_FONT)));

            assertThat(outcome).as("the outcome of the OK").isEqualTo(AfterCommit.CLOSE);
            assertThat(undo.history().canUndo()).as("an undo step after the OK").isTrue();
            assertThat(song.getMetadata().title().text()).as("the title after the OK").isEqualTo(OTHER_TITLE);
            assertThat(song.getFonts()).as("the fonts after the OK").isEqualTo(fontsWithLyrics(WIDER_LYRICS_FONT));

            undo.history().undo();

            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
            assertThat(song.getMetadata()).as("the metadata after one undo").isEqualTo(metadataBefore);
            assertThat(song.getFonts()).as("the fonts after one undo").isEqualTo(fonts);
        }
    }

    private static SongSettingsController controllerFor(Song song, DocumentFonts fonts) {
        song.setFonts(fonts);

        return new SongSettingsController(song, Script.LATIN);
    }

    private static SongSettings settingsWithLyrics(Song song, DocumentFont lyricsFont) {
        return new SongSettings(song.getMetadata(), fontsWithLyrics(lyricsFont));
    }
}
