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

/** The command that selects every element of the active line except the song's terminal. */
public final class SelectAllElementsAction extends UIAction {

    public static SelectAllElementsAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new SelectAllElementsAction(mainFrame, messageCenter);
    }

    private SelectAllElementsAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_SELECT_ALL_ELEMENTS.get())
                .withCommand("select-all-elements")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_A, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                // A selected line is the selection this action swaps for a selection of
                // every element on that line.
                .onSelectedLine(LineRule.SATISFIES)
                .and(
                    Flag.DISABLE_WHEN_PLAYING,
                    // Cmd/Ctrl-A is the platform shortcut for select-all inside a text field.
                    // A disabled menu item doesn't swallow the key, so the lyric editor keeps it.
                    Flag.DISABLE_WHEN_EDITING_TEXT
                )
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getScoreView().getSelectionCoordinator().canSelectAll();
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreView().getSelectionCoordinator().selectAll();
    }
}
