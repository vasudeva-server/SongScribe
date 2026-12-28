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

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;

import songscribe.Strings;
import songscribe.ui.action.Actions;

/** The Window menu. */
final class WindowMenu extends JMenu {

    WindowMenu(Actions actions) {
        super(Strings.get(Strings.MENU_WINDOW));

        add(actions.minimizeWindowAction);
        add(actions.zoomWindowAction);
        addSeparator();
        add(new JCheckBoxMenuItem(actions.toggleMessagesAction));
        addSeparator();
        add(new JCheckBoxMenuItem(actions.focusScoreAction));
    }
}
