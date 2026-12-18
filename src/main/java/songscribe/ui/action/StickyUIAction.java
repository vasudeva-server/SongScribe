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

import songscribe.ui.component.MainFrame;

/**
 * An action that a keyboard shortcut only checks: the shortcut does nothing when the action is
 * already checked, and otherwise checks it and performs it.
 */
public abstract non-sealed class StickyUIAction extends SelectableUIAction {

    protected StickyUIAction(MainFrame mainFrame, ActionPresentation presentation, Flag... flags) {
        super(mainFrame, presentation, flags);
    }

    @Override
    protected final void performAction(ActionEvent e) {
        if (isFromKeyboardShortcut(e)) {
            if (isSelected()) {
                return;
            }

            setSelected(true);
        }

        applySelectedState(e);
    }

    /**
     * Called after a click has set the state, or after a keyboard shortcut has checked the action.
     */
    protected abstract void applySelectedState(ActionEvent e);
}
