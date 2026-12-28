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

import java.awt.Container;
import java.util.List;
import java.util.Objects;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.TupletGrade;
import songscribe.ui.action.TupletAction;
import songscribe.ui.component.MainFrame;

/**
 * The grade items of a tuplet menu.
 * <p>
 * A grade the selection cannot become is left out rather than shown disabled. The grade of
 * the tuplet that the selection is exactly is always listed, so a selection that visibly is a
 * tuplet shows something checked.
 */
public final class TupletMenuItems {

    private TupletMenuItems() {
    }

    /** @param container a {@link JMenu} or a {@link JPopupMenu} */
    public static void rebuild(Container container, List<TupletAction> tupletActions) {
        container.removeAll();

        var checkedGrade = checkedGrade();
        var addedGrade = false;

        // Radio items with no ButtonGroup: the grade of the selected tuplet is checked via
        // Action.SELECTED_KEY, and a selection that is not exactly a tuplet leaves all of them
        // unchecked.
        for (var action : tupletActions) {
            if (action.isEnabled() || Objects.equals(action.getGrade(), checkedGrade)) {
                container.add(new JRadioButtonMenuItem(action));
                addedGrade = true;
            }
        }

        if (!addedGrade) {
            addNoneItem(container);
        }
    }

    static void addNoneItem(Container container) {
        var noneItem = new JMenuItem(Strings.get(Strings.MENU_NOTATION_TUPLET_NONE));
        noneItem.setEnabled(false);
        container.add(noneItem);
    }

    @Nullable
    private static TupletGrade checkedGrade() {
        return MainFrame.getInstance().getScoreViewController().tupletMenuState().checkedGrade();
    }
}
