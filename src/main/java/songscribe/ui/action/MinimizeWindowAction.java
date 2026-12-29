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

/**
 * Minimizes the main window.
 */
public final class MinimizeWindowAction extends UIAction {

    public static MinimizeWindowAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new MinimizeWindowAction(mainFrame, messageCenter);
    }

    private MinimizeWindowAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_WINDOW_MINIMIZE.get())
                .withCommand("window-minimize")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_M, UIUtils.MENU_SHORTCUT_MASK)),
            ZoomWindowAction.WINDOW_RULES
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().minimize();
    }
}
