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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import javax.swing.Icon;

/** Paints a component or an icon into an image, and compares the pixels of images. */
final class PixelCapture {

    /** The bits of an ARGB pixel that hold its color, without its alpha. */
    private static final int RGB_MASK = 0xFF_FFFF;

    private PixelCapture() {
    }

    static BufferedImage capture(Component component) {
        return AppDriver.readOnEventThread(
            () -> paintedImage(component.getWidth(), component.getHeight(), component::paint));
    }

    /**
     * The image holds the component with {@code marginViewPx} more on each side, where the paint that
     * falls outside the component shows.
     */
    static BufferedImage captureWithMargin(Component component, int marginViewPx) {
        return AppDriver.readOnEventThread(() -> {
            var width = component.getWidth() + 2 * marginViewPx;
            var height = component.getHeight() + 2 * marginViewPx;

            return paintedImage(width, height, graphics -> {
                // JComponent.paint clips to the size of the component when the graphics has no clip,
                // which leaves the margin empty whatever the component paints.
                graphics.setClip(0, 0, width, height);
                graphics.translate(marginViewPx, marginViewPx);
                component.paint(graphics);
            });
        });
    }

    static BufferedImage capture(Icon icon, Component host) {
        return AppDriver.readOnEventThread(() -> paintedImage(
            icon.getIconWidth(),
            icon.getIconHeight(),
            graphics -> icon.paintIcon(host, graphics, 0, 0)));
    }

    private static BufferedImage paintedImage(int width, int height, Consumer<? super Graphics2D> painter) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();

        try {
            painter.accept(graphics);
        } finally {
            graphics.dispose();
        }

        return image;
    }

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

    /** The smallest rectangle that holds every painted pixel, empty when none is painted. */
    static Rectangle inkBounds(BufferedImage image) {
        var whole = new Rectangle(image.getWidth(), image.getHeight());

        return boundsOfPixels(image, whole, argb -> new Color(argb, true).getAlpha() > 0);
    }

    /**
     * @param area its top left pixel must be background
     * @return the smallest rectangle that holds every pixel of {@code area} other than the
     *     background, empty when there is none
     */
    static Rectangle inkBounds(BufferedImage image, Rectangle area) {
        var background = image.getRGB(area.x, area.y);

        return boundsOfPixels(image, area, argb -> argb != background);
    }

    private static Rectangle boundsOfPixels(BufferedImage image, Rectangle area, IntPredicate isInk) {
        // A union ignores a rectangle only when its size is negative; an empty one adds its corner.
        var bounds = new Rectangle(-1, -1);

        for (var y = area.y; y < area.y + area.height; y++) {
            for (var x = area.x; x < area.x + area.width; x++) {
                if (isInk.test(image.getRGB(x, y))) {
                    bounds = bounds.union(new Rectangle(x, y, 1, 1));
                }
            }
        }

        return bounds;
    }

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
