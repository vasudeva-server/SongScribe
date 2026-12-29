/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component;

import javax.swing.JButton;

import net.engio.mbassy.listener.Handler;

import songscribe.message.MessageCenter;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.ToolTip;
import songscribe.ui.action.Actions;
import songscribe.ui.action.CycleModeAction;
import songscribe.ui.action.ModeAction;
import songscribe.ui.action.ModeActions;

/** A button that cycles between Edit Mode and Select Mode on each click. */
public final class ModeCycleButton extends JButton {

    private final CycleModeAction cycleModeAction;
    private final ModeActions modeActions;

    public ModeCycleButton(Actions actions, MessageCenter messageCenter) {
        cycleModeAction = actions.cycleModeAction;
        modeActions = actions.modeActions;
        var selectModeAction = modeActions.of(Mode.SELECT);
        Toolbar.showAsToolbarButtonOfSize(this, Toolbar.BUTTON_DIMENSION);
        setName(cycleModeAction.getActionCommand());

        updateButton(cycleModeAction.getCurrentAction());

        addActionListener(_ -> cycleModeAction.perform(this));

        // Not cycleModeAction, which is disabled while the user edits text: this button stays
        // enabled then.
        updateEnabled(selectModeAction);
        selectModeAction.addPropertyChangeListener(_ -> updateEnabled(selectModeAction));

        messageCenter.addProcessListener(this);
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        updateButton(modeActions.of(message.getMode()));
    }

    private void updateEnabled(ModeAction selectModeAction) {
        setEnabled(selectModeAction.isEnabled());
    }

    private void updateButton(ModeAction action) {
        action.showFaceOn(this);
        ToolTip.describe(this, action);
    }
}
