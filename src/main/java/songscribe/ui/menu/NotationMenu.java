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
import javax.swing.Action;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import songscribe.Strings;
import songscribe.ui.action.Actions;
import songscribe.ui.action.TupletAction;

/**
 * The Notation menu.
 * <p>
 * An action listed here must be turned off on a selected line by its own rules, with
 * {@code AvailabilityRules.onSelectedLine(LineRule.DISABLES)}, so that the rule holds whether
 * or not a menu was built.
 */
final class NotationMenu extends JMenu {

    NotationMenu(Actions actions) {
        super(Strings.MENU_NOTATION.get());

        add(createRadioMenu(Strings.MENU_NOTATION_DURATION, actions.durationActionGroup.getActions()));
        add(new JCheckBoxMenuItem(actions.restAction));
        add(createRadioMenu(Strings.MENU_NOTATION_DOT, actions.dotActionGroup.getActions()));
        add(createRadioMenu(Strings.MENU_NOTATION_ACCIDENTAL, actions.accidentalActionGroup.getActions()));

        addSeparator();

        add(createRadioMenu(Strings.MENU_NOTATION_REPEATS, actions.repeatActions));
        add(createBarlineMenu(actions));

        addSeparator();

        add(createArticulationMenu(actions));
        add(createTupletMenu(actions.tupletActions));
        add(createDynamicsMenu(actions));
        add(new JCheckBoxMenuItem(actions.trillAction));
        add(new JCheckBoxMenuItem(actions.fermataAction));
        add(new JCheckBoxMenuItem(actions.breathMarkAction));

        addSeparator();

        add(actions.glissandoAction);
        add(actions.fallAction);
        add(actions.toggleBeamAction);
        add(actions.toggleTieAction);
        add(createStemDirectionMenu(actions));

        addSeparator();

        add(actions.editLyricAction);
        add(actions.lineStartAction);

        addSeparator();

        for (var action : actions.staffAnnotationActions) {
            add(action);
        }

        addSeparator();

        add(actions.makeEndingAction);
    }

    private static void addRadioItems(JMenu menu, List<? extends Action> actions) {
        for (var action : actions) {
            menu.add(new JRadioButtonMenuItem(action));
        }
    }

    private static JMenu createRadioMenu(Strings.PlainKey titleKey, List<? extends Action> actions) {
        var menu = new JMenu(titleKey.get());
        addRadioItems(menu, actions);
        return menu;
    }

    private static JMenu createBarlineMenu(Actions actions) {
        var menu = createRadioMenu(Strings.MENU_NOTATION_BARLINES, actions.drawableBarlineActions);

        menu.addSeparator();

        // The final double barline trails the drawable barlines because it acts on the song's
        // auto-maintained terminal alone.
        menu.add(new JRadioButtonMenuItem(actions.finalDoubleBarlineAction));

        return menu;
    }

    private static JMenu createArticulationMenu(Actions actions) {
        var menu = new JMenu(Strings.MENU_NOTATION_ARTICULATION.get());
        menu.add(new JCheckBoxMenuItem(actions.accentAction));
        menu.add(new JCheckBoxMenuItem(actions.staccatoAction));
        return menu;
    }

    private static JMenu createTupletMenu(List<TupletAction> tupletActions) {
        var menu = new JMenu(Strings.MENU_NOTATION_TUPLET.get());

        // The submenu must not start empty: it is not established that an empty submenu of the
        // native macOS menu bar opens, and the listener below fills it only when it opens.
        TupletMenuItems.addNoneItem(menu.getPopupMenu());

        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                TupletMenuItems.rebuild(menu.getPopupMenu(), tupletActions);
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
        var menu = new JMenu(Strings.MENU_NOTATION_STEM_DIRECTION.get());
        menu.add(actions.flipStemDirectionAction);
        menu.add(actions.autoStemDirectionAction);
        return menu;
    }

    private static JMenu createDynamicsMenu(Actions actions) {
        var menu = new JMenu(Strings.MENU_NOTATION_DYNAMICS.get());
        menu.add(actions.hairpinCrescendoAction);
        menu.add(actions.hairpinDiminuendoAction);

        menu.addSeparator();

        addRadioItems(menu, actions.dynamicMarkingActionGroup.getActions());

        return menu;
    }
}
