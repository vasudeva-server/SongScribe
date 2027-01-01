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

package songscribe.ui.component;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;

import com.formdev.flatlaf.FlatClientProperties;
import org.jspecify.annotations.Nullable;

/**
 * A status bar button that shows a value and opens a menu of the values to choose. The menu opens with
 * the checked choice highlighted.
 *
 * @invariant The check mark is on the choice of the last {@link #checkOnly}, and on no choice when that
 *     was {@code null} or there was none. A click on a choice does not move it.
 */
final class StatusBarMenuButton extends JButton {

    private static final String DROP_DOWN_ARROW = " ▾";

    /** The theme makes each item at least as wide as a word, which is too wide for a short number. */
    private static final String CHOICE_STYLE = "minimumWidth: 0";

    private final AttachedPopup popup = AttachedPopup.below(this);

    private ButtonGroup choices = new ButtonGroup();

    private @Nullable JCheckBoxMenuItem checkedChoice = null;

    StatusBarMenuButton() {
        Toolbar.showAsToolbarButton(this);
        addActionListener(_ -> {
            popup.click();
            highlightCheckedChoice();
        });
    }

    /** Shows {@code text} with a drop-down arrow after it. */
    void setMenuText(String text) {
        setText(text + DROP_DOWN_ARROW);
    }

    /** The new item is not checked. */
    JCheckBoxMenuItem addChoice(String text) {
        var choice = new JCheckBoxMenuItem(text);
        choice.putClientProperty(FlatClientProperties.STYLE, CHOICE_STYLE);
        // A click moves the mark of a check box item by itself.
        choice.addActionListener(_ -> checkOnly(checkedChoice));
        choices.add(choice);
        popup.menu().add(choice);

        return choice;
    }

    void removeAllChoices() {
        popup.menu().removeAll();
        choices = new ButtonGroup();
        checkedChoice = null;
    }

    /** @param choice an item of the menu, or {@code null} when the value is none of the choices */
    void checkOnly(@Nullable JCheckBoxMenuItem choice) {
        checkedChoice = choice;

        if (choice == null) {
            // A group ignores setSelected(false) on its selected item.
            choices.clearSelection();
        } else {
            choice.setSelected(true);
        }
    }

    private void highlightCheckedChoice() {
        var menu = popup.menu();

        if (menu.isVisible() && checkedChoice != null) {
            MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[] {menu, checkedChoice});
        }
    }
}
