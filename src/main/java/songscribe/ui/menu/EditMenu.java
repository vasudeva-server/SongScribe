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
import songscribe.ui.action.Actions;

/** The Edit menu. */
final class EditMenu extends JMenu {

    EditMenu(Actions actions) {
        super(Strings.get(Strings.MENU_EDIT));

        add(actions.undoAction);
        add(actions.redoAction);
        addSeparator();

        add(actions.cutAction);
        add(actions.copyAction);
        add(actions.pasteAction);
        add(actions.deleteAction);
        add(actions.selectAllElementsAction);
        add(actions.deselectAction);

        addSeparator();

        add(createLineMenu(actions));

        if (!SystemInfo.isMacOS) {
            addSeparator();
            add(actions.preferencesAction);
        }
    }

    private static JMenu createLineMenu(Actions actions) {
        var menu = new JMenu(Strings.get(Strings.MENU_EDIT_INSERT_LINE));
        menu.add(actions.addLineAction);
        menu.add(actions.insertLineBeforeAction);
        menu.add(actions.insertLineAfterAction);
        return menu;
    }
}
