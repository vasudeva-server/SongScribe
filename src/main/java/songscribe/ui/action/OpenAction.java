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
 * Opens a song file that the user chooses.
 */
public final class OpenAction extends UIAction {

    public static OpenAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new OpenAction(mainFrame, messageCenter);
    }

    private OpenAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_FILE_OPEN.get())
                .withCommand("open-document")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.OPENS_DIALOG)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().showOpenDialog();
    }
}
