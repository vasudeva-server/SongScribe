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

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;

import org.jspecify.annotations.Nullable;

/**
 * Operations on, and constants of, Swing, AWT and JDK types. An operation that a type of this
 * repository owns goes on that type, never here. The one exception is {@link #spacingBorder}: Java
 * cannot declare a member of {@code FlatLafKey<T>} for one {@code T} only.
 */
public final class UIUtils {

    public static final int MENU_SHORTCUT_MASK = GraphicsEnvironment.isHeadless()
        ? InputEvent.CTRL_DOWN_MASK
        : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

    private static final int DOUBLE_CLICK_COUNT = 2;

    private static final int RGB_MASK = 0xFFFFFF;

    // HTML drops a space that follows a space or starts a line, and one that ends a line can merge
    // with a space of the surrounding HTML. A single space between words stays as it is, so the
    // text can wrap there.
    private static final Pattern COLLAPSIBLE_SPACE = Pattern.compile("(?<=^| ) | $", Pattern.MULTILINE);

    private UIUtils() {
    }

    /**
     * A root pane with no default button gets no click.
     *
     * @param component inside a root pane
     */
    public static void pressDefaultButton(JComponent component) {
        var defaultButton = component.getRootPane().getDefaultButton();

        if (defaultButton != null) {
            defaultButton.doClick();
        }
    }

    /**
     * @return an HTML fragment, without an {@code <html>} element, that shows {@code text} as
     *     plain text in Swing
     * @invariant {@code <}, {@code >} and {@code &} show as themselves, and so does text that
     *     spells an HTML entity or tag
     * @invariant each {@code \n} starts a new line
     * @invariant every space shows, those in a run and those that start or end a line included
     * @invariant each tab shows as one space
     */
    public static String plainTextHtml(String text) {
        // Ampersand first, so the ampersands introduced below are not escaped again. The kept
        // spaces and the line breaks come after the angle brackets, so neither is escaped.
        var escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace('\t', ' ');

        return COLLAPSIBLE_SPACE.matcher(escaped)
            .replaceAll("&nbsp;")
            .replace("\n", "<br>");
    }

    public static void beep() {
        Toolkit.getDefaultToolkit().beep();
    }

    /**
     * False for a press, a release or a click of another button while the left button is down.
     * Modifier keys are not consulted.
     *
     * @param e not a move or a drag, which name no button
     */
    public static boolean isLeftButton(MouseEvent e) {
        // SwingUtilities.isLeftMouseButton answers true for a press of any button while the left
        // button is down.
        return e.getButton() == MouseEvent.BUTTON1;
    }

    /** Modifier keys are not consulted. */
    public static boolean isLeftDoubleClick(MouseEvent e) {
        return isLeftButton(e) && e.getClickCount() == DOUBLE_CLICK_COUNT;
    }

    /** Other modifier keys are not consulted. */
    public static boolean isMenuShortcutKeyDown(InputEvent e) {
        return (e.getModifiersEx() & MENU_SHORTCUT_MASK) == MENU_SHORTCUT_MASK;
    }

    /** @return {@code null} when the point is outside {@code container} */
    public static @Nullable Component deepestComponentAtScreenPoint(Container container, Point screenPoint) {
        var point = new Point(screenPoint);
        SwingUtilities.convertPointFromScreen(point, container);

        return SwingUtilities.getDeepestComponentAt(container, point.x, point.y);
    }

    public static Border spacingBorder(FlatLafKey<Insets> flatLafKey) {
        var insets = flatLafKey.get();
        return BorderFactory.createEmptyBorder(insets.top, insets.left, insets.bottom, insets.right);
    }

    /**
     * The height is fixed at the preferred height that the component has now, so call this after
     * its children are added.
     */
    public static void flexWidthAtPreferredHeight(JComponent component) {
        var size = component.getPreferredSize();
        component.setMaximumSize(new Dimension(Short.MAX_VALUE, size.height));
        component.setMinimumSize(new Dimension(1, size.height));
    }

    /**
     * @return the color as {@code #rrggbb}: always two lower-case hexadecimal digits for each of
     *     red, green and blue, and nothing for the alpha
     */
    public static String hexRgb(Color color) {
        return String.format("#%06x", color.getRGB() & RGB_MASK);
    }
}
