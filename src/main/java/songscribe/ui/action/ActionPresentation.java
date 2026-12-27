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

    /** The picture of an action. */
    public sealed interface Icon {

        /**
         * A character of {@link songscribe.font.MusescoreIconFont}.
         *
         * @param text the character
         * @param fontSize the point size of that font
         */
        record Glyph(String text, int fontSize) implements Icon {}

        /**
         * An SVG icon.
         *
         * @param fileName of a file in the resource folder {@code icons}
         * @param scaledSize the length of the icon's longer side in view pixels; the aspect ratio
         *     is kept
         */
        record Svg(String fileName, int scaledSize) implements Icon {}

        /** An icon that is ready to draw. */
        record Image(javax.swing.Icon image) implements Icon {}
    }

    public static ActionPresentation named(String name) {
        return new ActionPresentation(name, null, null, null, null);
    }

    /**
     * For an action that appears in no menu and on no button, and is reached only by its
     * accelerator.
     */
    public static ActionPresentation unnamed() {
        return new ActionPresentation(null, null, null, null, null);
    }

    public ActionPresentation withGlyphIcon(String text, int fontSize) {
        return withIcon(new Icon.Glyph(text, fontSize));
    }

    public ActionPresentation withSvgIcon(String fileName, int scaledSize) {
        return withIcon(new Icon.Svg(fileName, scaledSize));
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

    /** An action with a tooltip needs a name, which heads the tooltip. */
    public ActionPresentation withTooltip(String text) {
        return new ActionPresentation(name, icon, actionCommand, accelerator, text);
    }
}
