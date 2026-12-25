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

package songscribe.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class ClipScopeTest extends UnitTest {

    private static final int CANVAS_SIZE = 20;
    private static final int SCALE = 2;
    private static final int OFFSET = 3;
    private static final Rectangle SHAPE = new Rectangle(2, 2, 10, 10);
    private static final Rectangle OVERLAPPING_CLIP = new Rectangle(6, 6, 10, 10);

    private record PaintCase(String description, @Nullable Rectangle clip, Rectangle painted) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<PaintCase> paintCases() {
        return Stream.of(
            new PaintCase("no earlier clip", null, SHAPE),
            new PaintCase("earlier clip", OVERLAPPING_CLIP, SHAPE.intersection(OVERLAPPING_CLIP)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("paintCases")
    void testScopePaintsOnlyWhereShapeAndEarlierClipAllow(PaintCase testCase) {
        var image = new BufferedImage(CANVAS_SIZE, CANVAS_SIZE, BufferedImage.TYPE_INT_ARGB);
        var g2 = image.createGraphics();
        g2.setClip(testCase.clip());
        g2.setColor(Color.BLACK);

        try (var _ = ClipScope.narrow(g2, SHAPE)) {
            g2.fillRect(0, 0, CANVAS_SIZE, CANVAS_SIZE);
        }

        for (var x = 0; x < CANVAS_SIZE; x++) {
            for (var y = 0; y < CANVAS_SIZE; y++) {
                assertThat(image.getRGB(x, y) != 0)
                    .as("painted at %d,%d", x, y)
                    .isEqualTo(testCase.painted().contains(x, y));
            }
        }

        g2.dispose();
    }

    private record RestoreCase(String description, @Nullable Rectangle clip, Consumer<Graphics2D> change) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<RestoreCase> restoreCases() {
        Consumer<Graphics2D> nothing = g2 -> {};
        Consumer<Graphics2D> transform = g2 -> {
            g2.translate(OFFSET, OFFSET);
            g2.scale(SCALE, SCALE);
        };

        return Stream.of(
            new RestoreCase("no earlier clip", null, nothing),
            new RestoreCase("earlier clip", OVERLAPPING_CLIP, nothing),
            new RestoreCase("earlier clip, transform changed in the scope", OVERLAPPING_CLIP, transform));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("restoreCases")
    void testClipAndTransformAreAsFoundAfterTheScope(RestoreCase testCase) {
        var image = new BufferedImage(CANVAS_SIZE, CANVAS_SIZE, BufferedImage.TYPE_INT_ARGB);
        var g2 = image.createGraphics();
        g2.translate(1, 1);
        g2.setClip(testCase.clip());
        var clip = g2.getClip();
        var transform = g2.getTransform();

        try (var _ = ClipScope.narrow(g2, SHAPE)) {
            testCase.change().accept(g2);
        }

        assertThat(g2.getClip()).isEqualTo(clip);
        assertThat(g2.getTransform()).isEqualTo(transform);
        g2.dispose();
    }
}
