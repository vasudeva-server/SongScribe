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
package songscribe.ui.playback;

import songscribe.Strings;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.ActionPresentation;
import songscribe.ui.action.AvailabilityRules;
import songscribe.ui.action.PreferenceToggleAction;
import songscribe.ui.component.MainFrame;

public final class PlayWithRepeatsAction extends PreferenceToggleAction {

    private static final int ICON_SIZE = 20;

    public static PlayWithRepeatsAction createAction(MainFrame mainFrame) {
        return new PlayWithRepeatsAction(mainFrame);
    }

    private PlayWithRepeatsAction(MainFrame mainFrame) {
        super(
            mainFrame,
            new Definition(
                Strings.get(Strings.ACTION_PLAY_REPEATS),
                new ActionPresentation.Icon.Glyph("\uF345", ICON_SIZE),
                "play-with-repeats",
                PrefsKey.PLAY_WITH_REPEATS,
                Strings.get(Strings.ACTION_PLAY_REPEATS_TOOLTIP)
            ),
            AvailabilityRules.DEFAULT.and(
                Flag.DISABLE_WHEN_PLAYING,
                Flag.DISABLE_WHEN_EDITING_TEXT,
                Flag.DISABLE_WHEN_MIDI_UNAVAILABLE
            )
        );
    }
}
