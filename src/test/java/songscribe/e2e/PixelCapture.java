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
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import javax.swing.Icon;

/** Paints a component or an icon into an image, and compares the pixels of images. */
final class PixelCapture {

    /** The bits of an ARGB pixel that hold its color, without its alpha. */
    private static final int RGB_MASK = 0xFF_FFFF;

    /** The alpha of a pixel that the ink covers wholly. */
    private static final int OPAQUE_ALPHA = 255;

    private PixelCapture() {
    }

    static BufferedImage capture(Component component) {
        return AppDriver.readOnEventThread(
            () -> paintedImage(new Dimension(component.getWidth(), component.getHeight()), component::paint));
    }

    /**
     * The image holds the component with {@code marginViewPx} more on each side, where the paint that
     * falls outside the component shows.
     */
    static BufferedImage captureWithMargin(Component component, int marginViewPx) {
        return AppDriver.readOnEventThread(() -> {
            var size = new Dimension(
                component.getWidth() + 2 * marginViewPx,
                component.getHeight() + 2 * marginViewPx);

            return paintedImage(size, graphics -> {
                // JComponent.paint clips to the size of the component when the graphics has no clip,
                // which leaves the margin empty whatever the component paints.
                graphics.setClip(0, 0, size.width, size.height);
                graphics.translate(marginViewPx, marginViewPx);
                component.paint(graphics);
            });
        });
    }

    static BufferedImage capture(Icon icon, Component host) {
        return AppDriver.readOnEventThread(() -> paintedImage(
            new Dimension(icon.getIconWidth(), icon.getIconHeight()),
            graphics -> icon.paintIcon(host, graphics, 0, 0)));
    }

    private static BufferedImage paintedImage(Dimension size, Consumer<? super Graphics2D> painter) {
        var image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();

        try {
            painter.accept(graphics);
        } finally {
            graphics.dispose();
        }

        return image;
    }

    static boolean containsColor(BufferedImage image, Rectangle bounds, Color color) {
        var rgb = color.getRGB() & RGB_MASK;

        // A pixel that nothing painted is 0, which has the color bits of black.
        return pixelsIn(image, bounds)
            .filter(PixelCapture::isPainted)
            .anyMatch(argb -> (argb & RGB_MASK) == rgb);
    }

    private static boolean isPainted(int argb) {
        return new Color(argb, true).getAlpha() > 0;
    }

    /**
     * @param image one whose background is transparent, as the capture of a component that is not
     *     opaque is
     * @return the painted area of {@code area} in pixels; a pixel that the ink covers in part counts
     *     in part
     */
    static double inkAmount(BufferedImage image, Rectangle area) {
        var alphaSum = pixelsIn(image, area)
            .mapToLong(argb -> new Color(argb, true).getAlpha())
            .sum();

        return (double) alphaSum / OPAQUE_ALPHA;
    }

    /** The ARGB values of the pixels of {@code area} that lie in the image. */
    private static IntStream pixelsIn(BufferedImage image, Rectangle area) {
        var within = area.intersection(new Rectangle(image.getWidth(), image.getHeight()));

        return IntStream.range(within.y, within.y + within.height)
            .flatMap(y -> IntStream.range(within.x, within.x + within.width).map(x -> image.getRGB(x, y)));
    }

    /** The smallest rectangle that holds every painted pixel, empty when none is painted. */
    static Rectangle inkBounds(BufferedImage image) {
        var whole = new Rectangle(image.getWidth(), image.getHeight());

        return boundsOfPixels(image, whole, PixelCapture::isPainted);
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
