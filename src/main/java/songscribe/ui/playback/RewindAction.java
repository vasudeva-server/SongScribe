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

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.ui.action.ActionPresentation;
import songscribe.ui.action.AvailabilityRules;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.MainFrame;

public final class RewindAction extends UIAction {

    private static final int ICON_SIZE = 20;

    public static RewindAction createAction(MainFrame mainFrame) {
        return new RewindAction(mainFrame);
    }

    private RewindAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_PLAY_REWIND))
                .withGlyphIcon("\uF448", ICON_SIZE)
                .withCommand("rewind")
                .withTooltip(Strings.get(Strings.ACTION_PLAY_REWIND_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_PERIOD, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT.and(
                Flag.DISABLE_WHEN_EDITING_TEXT,
                Flag.DISABLE_WHEN_SONG_EMPTY,
                Flag.DISABLE_WHEN_MIDI_UNAVAILABLE,
                // Rewinding only moves the sequencer and clears a highlight; it touches no grace state.
                Flag.ENABLED_DURING_GRACE_ENTRY
            )
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        PlaybackController.rewindToBeginning();
    }
}
