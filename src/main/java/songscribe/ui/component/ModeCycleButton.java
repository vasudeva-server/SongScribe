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

import javax.swing.DefaultButtonModel;

import net.engio.mbassy.listener.Handler;

import songscribe.message.MessageSubscription;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.action.Actions;
import songscribe.ui.action.CycleModeAction;
import songscribe.ui.action.ModeAction;
import songscribe.ui.action.ModeActions;

/** A button that cycles between Edit Mode and Select Mode on each click. */
public class ModeCycleButton extends ToolbarToggleButton {

    private final CycleModeAction cycleModeAction;
    private final ModeActions modeActions;

    public ModeCycleButton(Actions actions) {
        cycleModeAction = actions.cycleModeAction;
        modeActions = actions.modeActions;
        var selectModeAction = modeActions.of(Mode.SELECT);
        setName(ComponentNames.MODE_CYCLE_BUTTON);

        // Replace the ToggleButtonModel with a plain DefaultButtonModel so the
        // button has no sticky "selected" state. The selected state would latch
        // on press and leave a persistent highlight when the mouse is released
        // outside the button, because ToggleButtonModel toggles selection on
        // every armed release.
        setModel(new DefaultButtonModel());

        updateButton(cycleModeAction.getCurrentAction());

        addActionListener(e -> cycleModeAction.perform(this));

        // Not cycleModeAction, which is disabled while the user edits text: this button stays
        // enabled then. The two mode actions are always enabled and disabled together.
        selectModeAction.addPropertyChangeListener(_ -> setEnabled(selectModeAction.isEnabled()));

        MessageSubscription.addProcessListener(this);
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        updateButton(modeActions.of(message.getMode()));
    }

    private void updateButton(ModeAction action) {
        action.configureButton(this);
        setSelected(false);
    }
}
