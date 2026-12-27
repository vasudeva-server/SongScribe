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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.FontKey;
import songscribe.layout.LyricEditFitCalculator;
import songscribe.ui.LocalizedMessage;

/**
 * The document half of {@link SongSettingsDialog}: what it shows, what it may refuse, and what OK
 * writes.
 *
 * <p><strong>The line width is read but never written.</strong> It belongs to page setup.
 */
public final class SongSettingsController extends DialogController<SongSettingsInput, SongSettings> {

    private final Song song;
    private final Script activeScript;

    public SongSettingsController(Song song, Script activeScript) {
        this.song = song;
        this.activeScript = activeScript;
    }

    @Override
    protected SongSettingsInput read() {
        return new SongSettingsInput(
            currentSettings(),
            song.getLineWidthSs(),
            song.lyricWords(activeScript),
            song.hasTranslation()
        );
    }

    @Override
    protected boolean wouldChange(SongSettings values) {
        return !values.equals(currentSettings());
    }

    /**
     * One rule: the lyrics font must not break a line that fits today. It spans tabs, which is why
     * it is here and not in a tab.
     */
    @Override
    protected @Nullable ValidationFailure validate(SongSettings values) {
        if (LyricEditFitCalculator.fontFits(song, activeScript, values.fonts().getFont(FontKey.LYRICS))) {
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
    protected AfterCommit commit(SongSettings values) {
        return AfterCommit.from(song.edit(OpName.of(Strings.ACTION_EDIT_OP_SONG_SETTINGS), () -> {
            song.setMetadata(values.metadata());
            song.setFonts(values.fonts());
        }));
    }

    private SongSettings currentSettings() {
        return new SongSettings(song.getMetadata(), song.getFonts());
    }
}
