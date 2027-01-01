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
package songscribe.ui.menu;

import javax.swing.JMenu;

import com.formdev.flatlaf.util.SystemInfo;

import songscribe.Strings;
import songscribe.message.MessageCenter;
import songscribe.ui.action.ActionContext;
import songscribe.ui.action.Actions;
import songscribe.ui.action.QuitAction;
import songscribe.ui.component.MainFrame;

/** The File menu. */
final class FileMenu extends JMenu {

    FileMenu(MainFrame mainFrame, MessageCenter messageCenter, Actions actions) {
        super(Strings.MENU_FILE.get());
        var context = new ActionContext(mainFrame, messageCenter);

        add(actions.newAction);
        add(actions.openAction);
        add(new OpenRecentMenu(context, actions.clearRecentsAction));
        add(actions.closeWindowAction);

        addSeparator();

        add(actions.saveAction);
        add(actions.saveAsAction);
        add(actions.revertToSavedAction);

        addSeparator();

        add(actions.songSettingsAction);

        addSeparator();

        add(actions.pageSetupAction);
        add(actions.printAction);

        if (!SystemInfo.isMacOS) {
            addSeparator();
            var quitAction = QuitAction.createQuitAction(context);
            quitAction.updateEnabledState();
            add(quitAction);
        }
    }
}
