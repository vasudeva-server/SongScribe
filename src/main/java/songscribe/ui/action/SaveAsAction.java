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
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Saves the open song to a file that the user chooses.
 */
public final class SaveAsAction extends UIAction {

    public static SaveAsAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new SaveAsAction(mainFrame, messageCenter);
    }

    private SaveAsAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_FILE_SAVE_AS.get())
                .withCommand("save-as")
                .withAccelerator(
                    KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK + UIUtils.MENU_SHORTCUT_MASK)
                ),
            SaveAction.SAVE_RULES.and(Flag.OPENS_DIALOG)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().saveAs();
    }
}
