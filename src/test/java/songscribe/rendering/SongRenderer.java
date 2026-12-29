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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import songscribe.UnitTest;
import songscribe.message.MessageCenter;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;

/**
 * Renders songs to images for {@code scripts/compare-rendering.sh}. It asserts nothing, and a run
 * without the environment variable {@value #TARGET_VARIABLE} skips it. The script also compiles it
 * against older code, so the class uses only API that the older code has too.
 */
@EnabledIfEnvironmentVariable(named = SongRenderer.TARGET_VARIABLE, matches = ".+")
class SongRenderer extends UnitTest {

    /** The song folders, separated by {@link File#pathSeparator}. */
    private static final String SOURCE_VARIABLE = "RENDER_SONGS_FROM";
    static final String TARGET_VARIABLE = "RENDER_SONGS_TO";

    private static final String SONG_EXTENSION = ".musicxml";

    /**
     * A turn of the mouse wheel, in notches, that gives a zoom percent that is not a zoom stop. The
     * zoom is by the wheel because the older code has that zoom too, and it does not have
     * {@code ScoreView.zoomTo} with one argument.
     */
    private static final double WHEEL_ROTATION = -14.6;

    private static final Dimension VIEWPORT_SIZE = new Dimension(1800, 1400);

    /** Narrower than a beamed group, so a strip's edge cuts through every kind of mark. */
    private static final int STRIP_WIDTH = 80;

    private final List<CompletableFuture<Void>> writes = new ArrayList<>();
    private final List<String> refusedSongs = new ArrayList<>();
    private final List<String> strayStrips = new ArrayList<>();

    private record Song(String name, File file) {
    }

    private static String environment(String variable) {
        var value = System.getenv(variable);

        if (value == null) {
            throw new IllegalStateException(variable + " is not set: run scripts/compare-rendering.sh");
        }

        return value;
    }

    private static List<Song> songs() throws IOException {
        var songs = new ArrayList<Song>();
        var folders = environment(SOURCE_VARIABLE).split(File.pathSeparator);

        for (var i = 0; i < folders.length; i++) {
            var folder = Path.of(folders[i]);

            try (var paths = Files.walk(folder)) {
                var files = paths.filter(path -> path.toString().endsWith(SONG_EXTENSION))
                    .sorted()
                    .toList();

                for (var j = 0; j < files.size(); j++) {
                    var path = files.get(j);
                    var readablePath = folder.relativize(path).toString()
                        .replace(SONG_EXTENSION, "")
                        .replaceAll("[^A-Za-z0-9]+", "-");

                    // The readable part alone can be the same for two songs: it drops non-Latin letters.
                    songs.add(new Song(i + "-" + j + "-" + readablePath, path.toFile()));
                }
            }
        }

        return songs;
    }

    @Test
    void renderSongs() throws Exception {
        var target = Files.createDirectories(Path.of(environment(TARGET_VARIABLE)));
        var songs = songs();
        var processors = Runtime.getRuntime().availableProcessors();

        try (var encoders = Executors.newFixedThreadPool(processors)) {
            // Each waiting image holds megabytes, so painting must not run ahead of the encoders.
            var writer = new ImageWriter(target, encoders, new Semaphore(processors));
            SwingUtilities.invokeAndWait(() -> renderAll(songs, writer));
            writes.forEach(CompletableFuture::join);
        }

        Files.write(target.resolve(RenderingComparison.REFUSED_SONGS_FILE), refusedSongs);
        Files.write(target.resolve(RenderingComparison.STRAY_STRIPS_FILE), strayStrips);
    }

    private record ImageWriter(Path target, ExecutorService encoders, Semaphore permits) {

        CompletableFuture<Void> write(String name, BufferedImage image) {
            permits.acquireUninterruptibly();

            return CompletableFuture.runAsync(() -> {
                try {
                    ImageIO.write(image, "png", target.resolve(name + RenderingComparison.IMAGE_EXTENSION).toFile());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                } finally {
                    permits.release();
                }
            }, encoders);
        }
    }

    private void renderAll(List<Song> songs, ImageWriter writer) {
        var messageCenter = new MessageCenter();
        var view = new ScoreView(SongDocument.blank(messageCenter), messageCenter);

        // Swing lays out only a component tree that has a peer. Packing gives it one without showing it.
        var frame = new JFrame();
        frame.setContentPane(view.getScrollPane());
        view.getScrollPane().setPreferredSize(VIEWPORT_SIZE);
        frame.pack();

        for (var song : songs) {
            if (view.openFile(song.file())) {
                render(view, song.name() + "-default", writer);
                view.zoomTo(view.getViewScale().getZoomPercent().scaledByWheel(WHEEL_ROTATION));
                render(view, song.name() + "-magnified", writer);
            } else {
                refusedSongs.add(song.name());
            }
        }

        frame.dispose();
    }

    private void render(ScoreView view, String name, ImageWriter writer) {
        var selection = view.getSelectionCoordinator();
        selection.clearSelection();

        var page = view.getMainPanel();
        writes.add(writer.write(name, paint(page, null)));
        recordStrayStrips(page, name);

        for (var line : view.getSong().getLines()) {
            var lineName = name + "-line" + line.index();
            selection.activateLine(line);

            if (selection.canSelectAll()) {
                selection.selectAll();
                writes.add(writer.write(lineName + "-selected", paint(page, null)));
            }

            if (line.elementCount() > 0) {
                selection.selectSingleElement(line, line.elementCount() / 2);
                writes.add(writer.write(lineName + "-one-selected", paint(page, null)));
            }
        }
    }

    private void recordStrayStrips(Component page, String name) {
        var width = page.getWidth();

        for (var stripX = 0; stripX < width; stripX += STRIP_WIDTH) {
            var strip = new Rectangle(stripX, 0, STRIP_WIDTH, page.getHeight());
            var pixels = ((DataBufferInt) paint(page, strip).getRaster().getDataBuffer()).getData();
            var strayPixels = 0;

            for (var i = 0; i < pixels.length; i++) {
                if (pixels[i] != 0 && !strip.contains(i % width, i / width)) {
                    strayPixels++;
                }
            }

            if (strayPixels > 0) {
                var lastColumn = Math.min(stripX + STRIP_WIDTH, width) - 1;
                strayStrips.add("%s: %d pixels outside the strip at x %d to %d"
                    .formatted(name, strayPixels, stripX, lastColumn));
            }
        }
    }

    /** @param clip null to paint the whole component */
    private static BufferedImage paint(Component component, @Nullable Rectangle clip) {
        var image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var g2 = image.createGraphics();

        if (clip != null) {
            g2.setClip(clip);
        }

        component.paint(g2);
        g2.dispose();

        return image;
    }
}
