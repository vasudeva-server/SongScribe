/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.e2e;

import java.awt.Color;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.Icon;

import org.assertj.swing.edt.GuiActionRunner;

/** Paints a component or an icon into an image, and compares the pixels of images. */
final class PixelCapture {

    /** The bits of an ARGB pixel that hold its color, without its alpha. */
    private static final int RGB_MASK = 0xFF_FFFF;

    private PixelCapture() {
    }

    /** Paints {@code component} into an image of its own size. */
    static BufferedImage capture(Component component) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();

            try {
                component.paint(graphics);
            } finally {
                graphics.dispose();
            }

            return image;
        }));
    }

    /** Paints {@code icon} as {@code host} paints it, into an image of the icon's size. */
    static BufferedImage capture(Icon icon, Component host) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();

            try {
                icon.paintIcon(host, graphics, 0, 0);
            } finally {
                graphics.dispose();
            }

            return image;
        }));
    }

    /** Whether a pixel of {@code image} inside {@code bounds} has the RGB of {@code color}. */
    static boolean containsColor(BufferedImage image, Rectangle bounds, Color color) {
        var area = bounds.intersection(new Rectangle(image.getWidth(), image.getHeight()));
        var rgb = color.getRGB() & RGB_MASK;

        for (var y = area.y; y < area.y + area.height; y++) {
            for (var x = area.x; x < area.x + area.width; x++) {
                if ((image.getRGB(x, y) & RGB_MASK) == rgb) {
                    return true;
                }
            }
        }

        return false;
    }

    /** Whether two images have the same size and the same pixels. */
    static boolean samePixels(BufferedImage first, BufferedImage second) {
        if (first.getWidth() != second.getWidth() || first.getHeight() != second.getHeight()) {
            return false;
        }

        for (var y = 0; y < first.getHeight(); y++) {
            for (var x = 0; x < first.getWidth(); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) {
                    return false;
                }
            }
        }

        return true;
    }
}
