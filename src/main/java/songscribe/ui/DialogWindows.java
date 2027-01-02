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

package songscribe.ui;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import javax.swing.JDialog;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

/** What every dialog of the app gets: where it opens, and the keys that close it. */
public final class DialogWindows {

    public static final int SCREEN_MARGIN_VIEW_PX = 20;

    public static final double DIALOG_CENTER_HEIGHT_FRACTION = 0.375;

    private static final String CLOSE_ACTION_KEY = "action:WINDOW_CLOSING";

    private DialogWindows() {
    }

    /**
     * The dialog is centered across the window of {@code parent}, with its own center
     * {@value #DIALOG_CENTER_HEIGHT_FRACTION} of the way down that window, above the middle. It
     * stays {@value #SCREEN_MARGIN_VIEW_PX} view pixels inside the usable area of that window's
     * screen, and a dialog too large for that is shrunk to fit, but never below its minimum size.
     *
     * @param dialog already at the size to show, such as after {@code pack()}
     * @param parent a window or a component in one; {@code null}, or a component in no window, to
     *     place the dialog on the default screen in the same way
     */
    public static void position(JDialog dialog, @Nullable Component parent) {
        var window = getParentWindow(parent);
        var anchor = window != null ? window.getBounds() : UsableArea.ofScreenOf(null).area();
        var size = dialog.getSize();

        var x = anchor.x + (anchor.width - size.width) / 2;
        var y = anchor.y + (int) Math.round(anchor.height * DIALOG_CENTER_HEIGHT_FRACTION) - size.height / 2;

        dialog.setBounds(placementArea(parent).clamp(new Rectangle(x, y, size.width, size.height)));
    }

    /**
     * The area that {@link #position} keeps a dialog in. A dialog whose minimum size is larger than this
     * goes past it.
     *
     * @param parent as for {@link #position}
     */
    public static UsableArea placementArea(@Nullable Component parent) {
        return UsableArea.ofScreenOf(getParentWindow(parent)).inset(SCREEN_MARGIN_VIEW_PX);
    }

    /** Escape, and the menu shortcut with W, ask {@code dialog} to close. */
    public static void addCloseKeys(JDialog dialog) {
        Runnable dispatchClosing = () -> dialog.dispatchEvent(
            new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)
        );

        var rootPane = dialog.getRootPane();
        var keyStrokes = new KeyStroke[] {
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
            KeyStroke.getKeyStroke(KeyEvent.VK_W, UIUtils.MENU_SHORTCUT_MASK),
        };

        for (var keyStroke : keyStrokes) {
            ComponentKeyBinding.running(
                ComponentKeyBinding.Scope.IN_FOCUSED_WINDOW, keyStroke, CLOSE_ACTION_KEY, dispatchClosing
            ).bindTo(rootPane);
        }
    }

    private static @Nullable Window getParentWindow(@Nullable Component parent) {
        if (parent instanceof Window window) {
            return window;
        }

        return parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
    }
}
