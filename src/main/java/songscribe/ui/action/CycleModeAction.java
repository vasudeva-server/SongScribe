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

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The command that switches the score view to its other mode. */
public final class CycleModeAction extends UIAction {

    private final ModeActions modeActions;

    public static CycleModeAction createAction(
        MainFrame mainFrame, MessageCenter messageCenter, ModeActions modeActions
    ) {
        return new CycleModeAction(mainFrame, messageCenter, modeActions);
    }

    private CycleModeAction(MainFrame mainFrame, MessageCenter messageCenter, ModeActions modeActions) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.unnamed()
                .withCommand("cycle-mode")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_M, 0)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_EDITING_TEXT, Flag.DISABLE_WHEN_PLAYING)
        );
        this.modeActions = modeActions;
    }

    public ModeAction getCurrentAction() {
        return modeActions.of(getScoreView().getMode());
    }

    @Override
    protected void performAction(ActionEvent e) {
        modeActions.of(getScoreView().getMode().other()).perform(e.getSource());
    }
}
