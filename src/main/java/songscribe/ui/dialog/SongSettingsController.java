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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.FontKey;
import songscribe.layout.LyricEditFitCalculator;
import songscribe.layout.LyricFontMetrics;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;

/**
 * The document half of {@link SongSettingsDialog}: what it shows, what it may refuse, and what OK
 * writes.
 *
 * <p>Holds no document of its own: the dialog is reached from a cached menu action and outlives
 * every document, so the song and the view are resolved afresh on each call.
 *
 * <p><strong>The line width is read but never written.</strong> It belongs to page setup.
 */
public final class SongSettingsController extends DialogController<SongSettingsInput, SongSettingsOutput> {

    /**
     * A proposed change of lyrics font: the one in effect and the one being offered. The two
     * directions answer opposite questions, since {@link #lyricsFit} refuses a change that makes
     * a fitting line overflow and allows the reverse.
     *
     * <p>The two may be equal: an OK that changed only the title still asks the question.
     */
    private record LyricsFontChange(Font current, Font candidate) {}

    private final MainFrame mainFrame;

    public SongSettingsController(MainFrame mainFrame) {
        this.mainFrame = mainFrame;
    }

    @Override
    protected SongSettingsInput read() {
        var song = getSong();

        return new SongSettingsInput(
            song.getMetadata(),
            song.getFonts(),
            song.getLineWidthSs(),
            new LyricsContext(song.lyricWords(getScoreView().getActiveScript()), song.hasTranslation())
        );
    }

    /**
     * One rule: the lyrics font must not break a line that fits today. It spans tabs, which is why
     * it is here and not in a tab.
     */
    @Override
    protected @Nullable ValidationFailure validate(SongSettingsOutput values) {
        var lyricsFontChange = new LyricsFontChange(
            getSong().getFonts().getFont(FontKey.LYRICS),
            values.fonts().getFont(FontKey.LYRICS)
        );

        if (lyricsFit(getSong(), getScoreView().getActiveScript(), lyricsFontChange)) {
            return null;
        }

        return new ValidationFailure(
            Strings.ALERT_TITLE_LINES_DO_NOT_FIT,
            LocalizedMessage.of(Strings.ALERT_FONT_CHANGE_INVALID)
        );
    }

    /**
     * An OK is one undo step. An OK that changes nothing adds none, and leaves the document
     * clean.
     */
    @Override
    protected AfterCommit commit(SongSettingsOutput values) {
        var song = getSong();

        return AfterCommit.from(song.edit(OpName.of(Strings.ACTION_EDIT_OP_SONG_SETTINGS), () -> {
            // The song records nothing for an equal value, so an unchanged commit needs no change
            // detection here.
            song.setMetadata(values.metadata());
            song.setFonts(values.fonts());
        }));
    }

    private ScoreView getScoreView() {
        return mainFrame.getScoreView();
    }

    private Song getSong() {
        return getScoreView().getSong();
    }

    /**
     * Refuses a wider lyrics font that pushes a fitting line past the staff margin.
     *
     * <p><strong>A line that already overflows never refuses the change</strong>, so a narrower
     * font stays reachable from a document that is already broken.
     */
    private static boolean lyricsFit(Song song, Script activeScript, LyricsFontChange lyricsFont) {
        var currentFont = lyricsFont.current();
        var newFont = lyricsFont.candidate();

        if (newFont.equals(currentFont)) {
            return true;
        }

        var currentMeasurement = new LyricMeasurement(LyricFontMetrics.forFont(currentFont), activeScript);
        var newMeasurement = new LyricMeasurement(LyricFontMetrics.forFont(newFont), activeScript);

        for (var i = 0; i < song.lineCount(); i++) {
            var line = song.getLine(i);

            // Probe the candidate first: it accepts almost every real change, and continuing
            // here spares the baseline its own rebuild-and-solve of the line.
            if (LyricEditFitCalculator.lineFits(line, newMeasurement)) {
                continue;
            }

            if (LyricEditFitCalculator.lineFits(line, currentMeasurement)) {
                return false;
            }
        }

        return true;
    }
}
