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

import javax.swing.UIManager;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * The SVG icons that ship with the application, sized by their longer side. A filename names a
 * file in the bundled {@code icons} directory.
 */
public final class SvgIcons {

    private static final FlatSVGIcon.ColorFilter THEME_AWARE_FILTER =
        new FlatSVGIcon.ColorFilter(
            (component, color) -> {
                var foreground = component != null
                    ? component.getForeground()
                    : UIManager.getColor("Component.foreground");
                return foreground != null ? foreground : color;
            }
        );

    private SvgIcons() {}

    public static FlatSVGIcon scaled(String filename, int size) {
        return scaled(new FlatSVGIcon("icons/" + filename), size);
    }

    /** An icon drawn in the foreground color of the component that shows it. */
    public static FlatSVGIcon themed(String filename, int size) {
        var icon = scaled(filename, size);
        icon.setColorFilter(THEME_AWARE_FILTER);
        return icon;
    }

    private static FlatSVGIcon scaled(FlatSVGIcon icon, int size) {
        var scale = (float) size / Math.max(icon.getIconWidth(), icon.getIconHeight());

        if (scale != 1.0f) {
            return icon.derive(scale);
        }

        return icon;
    }
}
