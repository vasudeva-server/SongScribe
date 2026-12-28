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

import java.util.List;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import songscribe.Strings;
import songscribe.ui.action.Actions;
import songscribe.ui.action.TupletAction;

public class NotationMenu extends JMenu {

    public static final String NAME = Strings.get(Strings.MENU_NOTATION);

    public NotationMenu(Actions actions) {
        super(NAME);

        add(new DurationMenu(actions.durationActionGroup));
        add(new JCheckBoxMenuItem(actions.restAction));
        add(new DotMenu(actions.dotActionGroup));
        add(new AccidentalMenu(actions.accidentalActionGroup));

        addSeparator();

        add(new RepeatsMenu(actions.repeatActions));
        add(new BarlineMenu(actions));

        addSeparator();

        add(new ArticulationMenu(actions));
        add(createTupletMenu(actions.tupletActions));
        add(createDynamicsMenu(actions));
        add(new JCheckBoxMenuItem(actions.trillAction));
        add(new JCheckBoxMenuItem(actions.fermataAction));
        add(new JCheckBoxMenuItem(actions.breathMarkAction));

        addSeparator();

        add(new JMenuItem(actions.glissandoAction));
        add(new JMenuItem(actions.fallAction));
        add(new JMenuItem(actions.toggleBeamAction));
        add(new JMenuItem(actions.toggleTieAction));
        add(createStemDirectionMenu(actions));
        add(new JMenuItem(actions.editLyricAction));

        addSeparator();

        for (var action : actions.staffAnnotationActions) {
            add(action);
        }

        addSeparator();

        add(new JMenuItem(actions.makeEndingAction));
    }

    private static JMenu createTupletMenu(List<TupletAction> tupletActions) {
        var menu = new JMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));

        // The submenu must not start empty: it is not established that an empty submenu of the
        // native macOS menu bar opens, and the listener below fills it only when it opens.
        TupletMenuItems.addNoneItem(menu);

        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                TupletMenuItems.rebuild(menu, tupletActions);
            }

            @Override
            public void menuDeselected(MenuEvent e) {
            }

            @Override
            public void menuCanceled(MenuEvent e) {
            }
        });

        return menu;
    }

    private static JMenu createStemDirectionMenu(Actions actions) {
        var menu = new JMenu(Strings.get(Strings.MENU_NOTATION_STEM_DIRECTION));
        menu.add(new JMenuItem(actions.flipStemDirectionAction));
        menu.add(new JMenuItem(actions.autoStemDirectionAction));
        return menu;
    }

    private static JMenu createDynamicsMenu(Actions actions) {
        var menu = new JMenu(Strings.get(Strings.MENU_NOTATION_DYNAMICS));
        menu.add(new JMenuItem(actions.hairpinCrescendoAction));
        menu.add(new JMenuItem(actions.hairpinDiminuendoAction));

        menu.addSeparator();

        for (var action : actions.dynamicMarkingActionGroup.getActions()) {
            menu.add(new JRadioButtonMenuItem(action));
        }

        return menu;
    }
}
