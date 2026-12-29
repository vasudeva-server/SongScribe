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

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

import songscribe.error.RuntimeError;

/** The raster images that ship with the application. */
public final class BundledImages {

    private BundledImages() {}

    /**
     * @param path the classpath path of the image, with a leading slash. An image that is missing
     *             or cannot be read is fatal.
     */
    public static BufferedImage read(String path) {
        try (var stream = BundledImages.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw RuntimeError.missingResource("Image resource not found: " + path);
            }

            var image = ImageIO.read(stream);

            if (image == null) {
                throw RuntimeError.missingResource("Image resource of no known format: " + path);
            }

            return image;
        } catch (IOException e) {
            throw RuntimeError.missingResource("Error reading image resource '" + path + "'", e);
        }
    }
}
