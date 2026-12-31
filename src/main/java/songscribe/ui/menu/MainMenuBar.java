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

import javax.swing.JMenuBar;

import com.formdev.flatlaf.util.SystemInfo;

import songscribe.message.MessageCenter;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;

/**
 * The menu bar of the main window. Create it once: nothing releases what it creates.
 */
public final class MainMenuBar extends JMenuBar {

    public MainMenuBar(MainFrame mainFrame, MessageCenter messageCenter, Actions actions) {
        add(new FileMenu(mainFrame, messageCenter, actions));
        add(new EditMenu(actions));
        add(new NotationMenu(actions));
        add(new ViewMenu(actions));
        add(new WindowMenu(actions));

        if (!SystemInfo.isMacOS) {
            add(new HelpMenu(actions));
        }
    }
}
