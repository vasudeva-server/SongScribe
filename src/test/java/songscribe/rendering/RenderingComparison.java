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

package songscribe.rendering;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import javax.imageio.ImageIO;

import org.jspecify.annotations.Nullable;

/** Compares two folders that {@link SongRenderer} wrote, for {@code scripts/compare-rendering.sh}. */
final class RenderingComparison {

    static final String IMAGE_EXTENSION = ".png";

    /** One line for each song that the app did not open. */
    static final String REFUSED_SONGS_FILE = "refused-songs.txt";

    /** One line for each strip of a page that painted outside its clip. */
    static final String STRAY_STRIPS_FILE = "stray-strips.txt";

    /**
     * Not 1, because the Java launcher exits with 1 after an uncaught exception, and the script could not tell that
     * from a difference. {@code scripts/compare-rendering.sh} holds the same value.
     */
    private static final int DIFFERENCE_FOUND_STATUS = 3;

    private RenderingComparison() {
    }

    /** The same thing as the base has it and as the current code has it. */
    private record Sides<T>(T base, T current) {
    }

    /** @param args the folder of the base images, then the folder of the current images */
    public static void main(String[] args) throws IOException {
        var base = Path.of(args[0]);
        var current = Path.of(args[1]);
        var names = new TreeSet<>(imageNames(base));
        names.addAll(imageNames(current));

        if (names.isEmpty()) {
            throw new IllegalStateException("no image was rendered");
        }

        var differences = new ArrayList<String>();

        for (var name : names) {
            var difference = difference(new Sides<>(base.resolve(name), current.resolve(name)));

            if (difference != null) {
                differences.add(name + ": " + difference);
            }
        }

        var strayStrips = Files.readAllLines(current.resolve(STRAY_STRIPS_FILE));
        print(differences);
        print(strayStrips);
        var refusedSongs = new Sides<>(
            Files.readAllLines(base.resolve(REFUSED_SONGS_FILE)),
            Files.readAllLines(current.resolve(REFUSED_SONGS_FILE)));
        printRefused(refusedSongs.base(), "in the base");
        printRefused(refusedSongs.current(), "now");
        System.out.printf(
            "%d images compared, %d differ. Songs that did not open: %d in the base, %d now.%n",
            names.size(), differences.size(), refusedSongs.base().size(), refusedSongs.current().size());
        System.out.printf(
            "Strips that paint outside their clip: %d in the base, %d now.%n",
            Files.readAllLines(base.resolve(STRAY_STRIPS_FILE)).size(), strayStrips.size());

        if (!differences.isEmpty() || !strayStrips.isEmpty()) {
            System.exit(DIFFERENCE_FOUND_STATUS);
        }
    }

    private static void print(Collection<String> lines) {
        lines.forEach(System.out::println);
    }

    private static void printRefused(Collection<String> songNames, String side) {
        songNames.forEach(name -> System.out.println(name + ": did not open " + side));
    }

    private static List<String> imageNames(Path folder) throws IOException {
        try (var paths = Files.list(folder)) {
            return paths.map(path -> path.getFileName().toString())
                .filter(name -> name.endsWith(IMAGE_EXTENSION))
                .toList();
        }
    }

    /** Null when the two images are the same. */
    private static @Nullable String difference(Sides<Path> paths) throws IOException {
        var base = paths.base();
        var current = paths.current();

        if (!Files.exists(base)) {
            return "only the current code renders it";
        }

        if (!Files.exists(current)) {
            return "only the base renders it";
        }

        // The encoder is deterministic, so equal files need no decoding.
        if (Files.mismatch(base, current) < 0) {
            return null;
        }

        return pixelDifference(new Sides<>(ImageIO.read(base.toFile()), ImageIO.read(current.toFile())));
    }

    private static @Nullable String pixelDifference(Sides<BufferedImage> images) {
        var base = images.base();
        var current = images.current();
        var width = base.getWidth();
        var height = base.getHeight();

        if (width != current.getWidth() || height != current.getHeight()) {
            return "the size changed from %dx%d to %dx%d"
                .formatted(width, height, current.getWidth(), current.getHeight());
        }

        var count = 0;
        // A negative size marks a rectangle that holds no point yet.
        var bounds = new Rectangle(-1, -1);

        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                if (base.getRGB(x, y) != current.getRGB(x, y)) {
                    count++;
                    bounds.add(new Rectangle(x, y, 1, 1));
                }
            }
        }

        if (count == 0) {
            return null;
        }

        return "%d pixels differ, in x %d to %d, y %d to %d"
            .formatted(count, bounds.x, bounds.x + bounds.width - 1, bounds.y, bounds.y + bounds.height - 1);
    }
}
