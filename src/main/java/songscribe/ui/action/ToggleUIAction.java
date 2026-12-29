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
 * An action whose checked state belongs to it: a keyboard shortcut flips the state, as a click on
 * its button does.
 */
public abstract non-sealed class ToggleUIAction extends SelectableUIAction {

    protected ToggleUIAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    @Override
    protected final void performAction(ActionEvent e) {
        if (isFromKeyboardShortcut(e)) {
            setSelected(!isSelected());
        }

        applySelectedState(e);
    }

    /**
     * Called after the state has been flipped, whether by a click or by a keyboard shortcut.
     */
    protected abstract void applySelectedState(ActionEvent e);
}
