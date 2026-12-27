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

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import net.engio.mbassy.listener.Handler;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.ActionPresentation;
import songscribe.ui.action.AvailabilityRules;
import songscribe.ui.component.MainFrame;

public final class PlayStopAction extends SequencerAction {

    private static final String PLAY_NAME = Strings.get(Strings.ACTION_PLAY_PLAY);
    private static final String PLAY_TOOLTIP = Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP);

    private static final String STOP_NAME = Strings.get(Strings.ACTION_PLAY_STOP);
    private static final String STOP_TOOLTIP = Strings.get(Strings.ACTION_PLAY_STOP_TOOLTIP);

    private static final String BLOCKED_TOOLTIP = Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP);

    private static final int ICON_SIZE = 20;

    private static final ActionPresentation.Icon PLAY_ICON = new ActionPresentation.Icon.Glyph("\uF446", ICON_SIZE);
    private static final ActionPresentation.Icon STOP_ICON = new ActionPresentation.Icon.Glyph("\uF447", ICON_SIZE);

    // Never disposed: the action lives for the process.
    private final Bindings preferenceBindings = new Bindings();

    public static PlayStopAction createAction(MainFrame mainFrame) {
        return new PlayStopAction(mainFrame);
    }

    private PlayStopAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(PLAY_NAME)
                .withIcon(PLAY_ICON)
                .withCommand("play")
                .withTooltip(PLAY_TOOLTIP)
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)),
            AvailabilityRules.DEFAULT.and(
                Flag.DISABLE_WHEN_EDITING_TEXT,
                Flag.DISABLE_WHEN_SONG_EMPTY,
                Flag.DISABLE_WHEN_MIDI_UNAVAILABLE,
                // Playback only reads the song. The playing indices it pushes into a line
                // component color a note and nothing more, so one that a grace note shifts
                // highlights the wrong note until the next update and touches no grace state.
                Flag.ENABLED_DURING_GRACE_ENTRY
            )
        );
        preferenceBindings.onNotify(Prefs.property(PrefsKey.PLAY_WITH_REPEATS), this::updateEnabledState);
    }

    // The label mirrors playback state rather than tracking its own — a play
    // that bails out early posts no notification and must leave the button on Play.
    @Handler
    public void playbackStateDidChange(PlaybackStateDidChangeNotification message) {
        if (message.getState() == PlaybackState.PLAYING) {
            toggleToStop();
        } else {
            toggleToPlay();
        }
    }

    /** Also shows why Play is disabled while a lint finding blocks playback. */
    @Override
    public boolean updateEnabledState() {
        var enabled = super.updateEnabledState();
        applyTooltip();
        return enabled;
    }

    @Override
    protected boolean enableFromOwnRule() {
        return playbackIsAllowed();
    }

    @Override
    protected void performAction(ActionEvent e) {
        PlaybackController.togglePlayStop();
    }

    /**
     * Reads the preference, not the playback controller, so the answer does not depend on which
     * observer of the preference runs first.
     */
    private boolean playbackIsAllowed() {
        return PlaybackController.isPlaying()
            || !Prefs.get(PrefsKey.PLAY_WITH_REPEATS)
            || !getScoreView().getLintReport().blocksPlaybackWithRepeats();
    }

    private void toggleToPlay() {
        setName(PLAY_NAME);
        setIcon(PLAY_ICON);
        applyTooltip();
    }

    private void toggleToStop() {
        setName(STOP_NAME);
        setIcon(STOP_ICON);
        applyTooltip();
    }

    private void applyTooltip() {
        String tooltip;

        if (PlaybackController.isPlaying()) {
            tooltip = STOP_TOOLTIP;
        } else if (playbackIsAllowed()) {
            tooltip = PLAY_TOOLTIP;
        } else {
            tooltip = BLOCKED_TOOLTIP;
        }

        putValue(SHORT_DESCRIPTION, tooltip);
    }
}
