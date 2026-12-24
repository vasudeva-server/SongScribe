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

package songscribe.ui.edit;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;
import songscribe.prefs.PrefsKey;

/**
 * Callback interface for ScoreView actions needed by EditModeManager.
 */
public interface ScoreActions {

    /**
     * The single authority for which preferences {@link #syncPlaybackPrefs()} applies, itself or
     * through the playback that it rebuilds.
     */
    Set<PrefsKey> PLAYBACK_SYNC_PREFS_KEYS = Set.of(
        PrefsKey.PLAY_INSERTED_NOTE,
        PrefsKey.PLAY_WITH_REPEATS,
        PrefsKey.INSTRUMENT,
        PrefsKey.PLAYBACK_TEMPO,
        PrefsKey.PLAYBACK_NOTE_DURATION,
        PrefsKey.PLAYBACK_VOLUME
    );

    void repaint();

    /**
     * The preview is not placed. Inside an edit, the change of the song then places it. Elsewhere,
     * the preview must be placed once the layout of the changed line is discarded.
     */
    void replacePreviewElement(@Nullable StaffElement element);

    /** Applies exactly the keys in {@link #PLAYBACK_SYNC_PREFS_KEYS}, so the two change together. */
    void syncPlaybackPrefs();

    void relayoutPage();

    void setKeyBindingsEnabled(boolean enabled);
}
