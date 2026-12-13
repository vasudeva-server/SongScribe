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

package songscribe.ui.component;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.layout.LyricRenderMetrics;

/**
 * Gives one {@link ScoreView}'s components the fonts of its song, and owns the
 * {@link LyricRenderMetrics} derived from the lyrics font.
 * <p>
 * The metrics cache the lyrics font's hyphen and space widths, so {@link #applyFonts} runs each
 * time the view gets a song or its song changes its fonts.
 */
final class DocumentFontManager {

    private final ScoreView scoreView;

    @Nullable private LyricRenderMetrics lyricRenderMetrics = null;

    DocumentFontManager(ScoreView scoreView) {
        this.scoreView = scoreView;
    }

    /**
     * Must be called before the view lays out the score in the song's present fonts.
     */
    void applyFonts() {
        var fonts = scoreView.getSong().getFonts();
        var mainPanel = scoreView.getMainPanel();

        rebuildLyricRenderMetrics();
        var textPanel = mainPanel.getTextPanel();
        var lyricsFont = fonts.getLyricsFont();
        mainPanel.getTitleComponent().setFont(fonts.getTitleFont());
        mainPanel.getSubtitleComponent().setFont(fonts.getSubtitleFont());
        textPanel.getUnderLyricsComponent().setFont(lyricsFont);
        textPanel.getBanglaLyricsComponent().setFont(fonts.getBanglaFont());
        textPanel.getTranslationComponent().setFont(lyricsFont);
        mainPanel.getFootnotesComponent().setFont(fonts.getFootnoteFont());
        scoreView.revalidate();
    }

    /**
     * Null when StaffPanel has not populated them yet.
     */
    @Nullable LyricRenderMetrics findLyricRenderMetrics() {
        return lyricRenderMetrics;
    }

    LyricRenderMetrics getLyricRenderMetrics() {
        if (lyricRenderMetrics == null) {
            throw RuntimeError.exit(
                "LyricRenderMetrics accessed before StaffPanel populated it");
        }

        return lyricRenderMetrics;
    }

    /**
     * Must be called before any line layout runs, so layout reads up-to-date hyphen and space
     * widths.
     */
    void rebuildLyricRenderMetrics() {
        var lyricsFont = scoreView.getSong().getFonts().getLyricsFont();

        if (lyricRenderMetrics != null && lyricRenderMetrics.lyricsFont().equals(lyricsFont)) {
            return;
        }

        lyricRenderMetrics = LyricRenderMetrics.forFont(lyricsFont);
    }
}
