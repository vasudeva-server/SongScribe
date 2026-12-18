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

package songscribe.ui.action;

import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import static songscribe.util.StringUtils.toKebabCase;

/**
 * What an action shows in a menu and on a toolbar button, and the key that fires it. A
 * {@code null} part is one the action does not have. Build one with {@link #named} or
 * {@link #unnamed} and the {@code with} methods, which name each part, so a call site cannot
 * pass the tooltip as the name.
 *
 * @param accelerator the key that fires the action from anywhere in the main window
 */
public record ActionPresentation(
    @Nullable String name,
    @Nullable Icon icon,
    @Nullable String actionCommand,
    @Nullable KeyStroke accelerator,
    @Nullable String tooltip
) {

    /**
     * @param source a tagged character of an icon font, or the file name of an SVG icon
     * @param size the font size of a font icon, or the scaled size of an SVG icon
     */
    public record Icon(String source, int size) {}

    public static ActionPresentation named(String name) {
        return new ActionPresentation(name, null, null, null, null);
    }

    /**
     * The action command is the name in kebab case, so it follows the language of the name.
     */
    public static ActionPresentation namedWithKebabCommand(String name) {
        return named(name).withCommand(toKebabCase(name));
    }

    /**
     * For an action that appears in no menu and on no button, and is reached only by its
     * accelerator.
     */
    public static ActionPresentation unnamed() {
        return new ActionPresentation(null, null, null, null, null);
    }

    public ActionPresentation withIcon(String source, int size) {
        return withIcon(new Icon(source, size));
    }

    public ActionPresentation withIcon(Icon image) {
        return new ActionPresentation(name, image, actionCommand, accelerator, tooltip);
    }

    public ActionPresentation withCommand(String command) {
        return new ActionPresentation(name, icon, command, accelerator, tooltip);
    }

    public ActionPresentation withAccelerator(KeyStroke keyStroke) {
        return new ActionPresentation(name, icon, actionCommand, keyStroke, tooltip);
    }

    public ActionPresentation withTooltip(String text) {
        return new ActionPresentation(name, icon, actionCommand, accelerator, text);
    }
}
