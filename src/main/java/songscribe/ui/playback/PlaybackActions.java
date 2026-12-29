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
import songscribe.message.MessageCenter;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.ActionContext;
import songscribe.ui.action.ActionPresentation;
import songscribe.ui.action.AvailabilityRules;
import songscribe.ui.action.PreferenceToggleAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.MainFrame;

/**
 * The commands that control playback.
 */
public final class PlaybackActions {

    static final int ICON_SIZE = 20;

    private static final AvailabilityRules TOGGLE_RULES = AvailabilityRules.DEFAULT.and(
        UIAction.Flag.DISABLE_WHEN_PLAYING,
        UIAction.Flag.DISABLE_WHEN_EDITING_TEXT,
        UIAction.Flag.DISABLE_WHEN_MIDI_UNAVAILABLE
    );

    private final PlayStopAction playStop;
    private final RewindAction rewind;
    private final PreferenceToggleAction playWithRepeats;
    private final PreferenceToggleAction loopPlayback;

    public PlaybackActions(MainFrame mainFrame, MessageCenter messageCenter) {
        var context = new ActionContext(mainFrame, messageCenter);
        playStop = new PlayStopAction(context);
        rewind = new RewindAction(context);
        playWithRepeats = new PreferenceToggleAction(
            context,
            new PreferenceToggleAction.Definition(
                Strings.ACTION_PLAY_REPEATS.get(),
                new ActionPresentation.Icon.Glyph("\uF345", ICON_SIZE),
                "play-with-repeats",
                PrefsKey.PLAY_WITH_REPEATS,
                Strings.ACTION_PLAY_REPEATS_TOOLTIP.get()
            ),
            TOGGLE_RULES
        );
        loopPlayback = new PreferenceToggleAction(
            context,
            new PreferenceToggleAction.Definition(
                Strings.ACTION_PLAY_LOOP.get(),
                new ActionPresentation.Icon.Glyph("\uF358", ICON_SIZE),
                "loop-playback",
                PrefsKey.LOOP_PLAYBACK,
                Strings.ACTION_PLAY_LOOP_TOOLTIP.get()
            ),
            TOGGLE_RULES
        );

        // Not in the constructor of an action: the rule of a subclass would run before its fields
        // are set.
        playStop.updateEnabledState();
        rewind.updateEnabledState();
        playWithRepeats.updateEnabledState();
        loopPlayback.updateEnabledState();
    }

    public PlayStopAction playStop() {
        return playStop;
    }

    public RewindAction rewind() {
        return rewind;
    }

    public PreferenceToggleAction playWithRepeats() {
        return playWithRepeats;
    }

    public PreferenceToggleAction loopPlayback() {
        return loopPlayback;
    }
}
