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

import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;

import org.jspecify.annotations.Nullable;

/**
 * The part of a screen that a window may cover, or that part less a margin. A screen's usable area
 * leaves out what the system keeps at its edges; it is used rather than the full bounds because
 * Swing measures its own popups against it, and overrules anything larger.
 */
public record UsableArea(Rectangle area) {

    /**
     * @param window {@code null} to measure the default screen. A window not yet made
     *               displayable is on no screen and measures the default one too.
     */
    public static UsableArea ofScreenOf(@Nullable Window window) {
        var configuration = window == null ? null : window.getGraphicsConfiguration();

        return of(configuration == null ? defaultConfiguration() : configuration);
    }

    /** The area of the screen that holds {@code point}, or of the default screen when none does. */
    public static UsableArea at(Point point) {
        for (var device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            var configuration = device.getDefaultConfiguration();

            if (configuration.getBounds().contains(point)) {
                return of(configuration);
            }
        }

        return of(defaultConfiguration());
    }

    public static UsableArea of(GraphicsConfiguration configuration) {
        var bounds = configuration.getBounds();
        var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);

        bounds.x += insets.left;
        bounds.y += insets.top;
        bounds.width -= insets.left + insets.right;
        bounds.height -= insets.top + insets.bottom;

        return new UsableArea(bounds);
    }

    public UsableArea inset(int marginViewPx) {
        var insetArea = new Rectangle(area);
        insetArea.grow(-marginViewPx, -marginViewPx);

        return new UsableArea(insetArea);
    }

    /**
     * @return the rectangle inside this area that is nearest to {@code bounds}
     * @invariant the result lies wholly inside this area
     * @invariant each of its width and height is that of {@code bounds}, or that of the area when
     *     {@code bounds} is larger
     * @invariant on each axis its position is that of {@code bounds}, moved only as far as needed
     *     to lie inside the area
     */
    public Rectangle clamp(Rectangle bounds) {
        var width = Math.min(bounds.width, area.width);
        var height = Math.min(bounds.height, area.height);
        var x = Math.clamp(bounds.x, area.x, area.x + area.width - width);
        var y = Math.clamp(bounds.y, area.y, area.y + area.height - height);

        return new Rectangle(x, y, width, height);
    }

    private static GraphicsConfiguration defaultConfiguration() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment()
            .getDefaultScreenDevice()
            .getDefaultConfiguration();
    }
}
