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
import songscribe.ui.component.MainFrame;

/**
 * Saves the open song to a file that the user chooses.
 */
public final class SaveAsAction extends UIAction {

    public static SaveAsAction createAction(MainFrame mainFrame) {
        return new SaveAsAction(mainFrame);
    }

    private SaveAsAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_FILE_SAVE_AS))
                .withCommand("save-as")
                .withAccelerator(
                    KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK + UIUtils.MENU_SHORTCUT_MASK)
                ),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.OPENS_DIALOG)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().saveAs();
    }
}
