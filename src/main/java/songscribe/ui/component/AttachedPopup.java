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

import java.awt.EventQueue;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * The popup menu of one button. Clicks on the button open and close it in turn, and it takes the
 * colors of a new theme also while it is closed.
 */
final class AttachedPopup {

    private final AbstractButton button;
    private final Supplier<Point> location;
    private final JPopupMenu menu = new JPopupMenu();

    private Runnable restyling = () -> {
    };

    private boolean closedByCurrentPress = false;

    /**
     * @param location where the top left corner of the menu opens, in the coordinates of
     *                 {@code button}. It is asked at each opening
     */
    AttachedPopup(AbstractButton button, Supplier<Point> location) {
        this.button = button;
        this.location = location;

        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {
                closedByCurrentPress = isCurrentEventPressOnButton();
            }
        });

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent event) {
                // The action of the button runs in the mouseReleased of the listener that Swing
                // installs, which can come after this one: a theme change installs it again.
                SwingUtilities.invokeLater(() -> closedByCurrentPress = false);
            }
        });

        // A closed menu is in no window, so a theme change does not reach it. Each theme change
        // gives the button a new UI.
        button.addPropertyChangeListener("UI", _ -> {
            SwingUtilities.updateComponentTreeUI(menu);
            restyling.run();
        });
    }

    /** A popup that opens below {@code button}, at the left edge of its visible face. */
    static AttachedPopup below(AbstractButton button) {
        return new AttachedPopup(button, () -> new Point(Toolbar.faceLeftViewPx(button), button.getHeight()));
    }

    JPopupMenu menu() {
        return menu;
    }

    /** Call this from the action listener of the button, once for each click. */
    void click() {
        if (menu.isVisible()) {
            menu.setVisible(false);
        } else if (!closedByCurrentPress) {
            var point = location.get();
            menu.show(button, point.x, point.y);
        }
    }

    /**
     * A new theme resets the look of the menu, so a look that differs from the theme's is set in
     * {@code restyling}, which runs now and after each theme change. A second call replaces the
     * first.
     */
    void restyleWith(Runnable restyling) {
        this.restyling = restyling;
        restyling.run();
    }

    /**
     * Swing closes the menu at a press outside it and still delivers the press. Escape also cancels
     * the menu, so the position of the mouse does not tell what closed it.
     */
    private boolean isCurrentEventPressOnButton() {
        if (!(EventQueue.getCurrentEvent() instanceof MouseEvent event) || event.getID() != MouseEvent.MOUSE_PRESSED) {
            return false;
        }

        // The source of the event can be the window.
        return SwingUtilities.getDeepestComponentAt(event.getComponent(), event.getX(), event.getY()) == button;
    }
}
