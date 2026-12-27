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
import songscribe.ui.component.MainFrame;

public final class DeselectAction extends UIAction {

    public static DeselectAction createAction(MainFrame mainFrame) {
        return new DeselectAction(mainFrame);
    }

    private DeselectAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_EDIT_DESELECT))
                .withCommand("deselect")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                // A selected line is still a selection this action must be able to dismiss.
                .onSelectedLine(LineRule.SATISFIES)
                .and(Flag.DISABLE_WHEN_PLAYING)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        // The menu and the accelerator reach this while another component holds focus, and the
        // key then belongs to that component, not to the score's selection.
        if (!getScoreView().isFocusOwner()) {
            return;
        }

        getScoreView().clearSelection();
    }
}
