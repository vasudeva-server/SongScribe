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

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * An action that the user can check but not uncheck: choosing it again, by a click or by a keyboard
 * shortcut, leaves it checked and does nothing.
 */
public abstract non-sealed class StickyUIAction extends SelectableUIAction {

    protected StickyUIAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    @Override
    protected final void performAction(ActionEvent e) {
        if (isFromKeyboardShortcut(e)) {
            if (isSelected()) {
                return;
            }

            setSelected(true);
        } else if (!isSelected()) {
            // A Swing check box menu item flips the state before it performs the action, so the
            // action was checked when the user chose it.
            setSelected(true);
            return;
        }

        applySelectedState(e);
    }

    /**
     * The action is already checked when this is called.
     */
    protected abstract void applySelectedState(ActionEvent e);
}
