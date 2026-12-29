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
import javax.swing.JRootPane;

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Base for actions with a checked state. A toolbar button or a checkbox menu item flips the state
 * itself before the action is performed, and a keyboard shortcut does not, so each permitted base
 * states what a keyboard shortcut does to the state.
 */
@SuppressWarnings("NonStaticInitializer")
public abstract sealed class SelectableUIAction extends UIAction
    implements UIAction.Selectable
    permits ToggleUIAction, StickyUIAction, MirroredUIAction {

    { putValue(SELECTED_KEY, false); }

    protected SelectableUIAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    @Override
    public boolean isSelected() {
        return Boolean.TRUE.equals(getValue(SELECTED_KEY));
    }

    @Override
    public void setSelected(boolean selected) {
        putValue(SELECTED_KEY, selected);
    }

    /**
     * Keyboard shortcuts are bound in the window's root pane, which Swing passes as the source.
     */
    static boolean isFromKeyboardShortcut(ActionEvent e) {
        return e.getSource() instanceof JRootPane;
    }
}
