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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Moves keyboard focus to the score.
 */
public final class FocusScoreAction extends MirroredUIAction {

    public static FocusScoreAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new FocusScoreAction(mainFrame, messageCenter);
    }

    // No DISABLE_WHEN_EDITING_TEXT: the in-place lyric editor commits when it loses focus, or
    // keeps focus when the lyric does not fit, so moving focus never leaves an edit half done.
    private FocusScoreAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_WINDOW_SCORE.get())
                .withCommand("window-score")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_0, UIUtils.MENU_SHORTCUT_MASK)),
            // Moves focus only; the document is untouched.
            AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        var mainFrame = getMainFrame();
        mainFrame.focusScore();
        mainFrame.syncScoreAction();
    }
}
