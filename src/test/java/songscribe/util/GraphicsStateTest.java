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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class GraphicsStateTest extends UnitTest {

    private static final int CANVAS_SIZE = 20;
    private static final int FOUND_OFFSET = 3;
    private static final int CHANGED_OFFSET = 5;
    private static final int FOUND_STROKE_WIDTH = 3;
    private static final int CHANGED_STROKE_WIDTH = 7;
    private static final int FOUND_FONT_SIZE = 11;
    private static final int CHANGED_FONT_SIZE = 17;

    private record RestoreCase(
        String description, Consumer<Graphics2D> change, Function<Graphics2D, Object> read) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<RestoreCase> restoreCases() {
        return Stream.of(
            new RestoreCase("paint", g2 -> g2.setColor(Color.GREEN), Graphics2D::getPaint),
            new RestoreCase(
                "font",
                g2 -> g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, CHANGED_FONT_SIZE)),
                Graphics2D::getFont),
            new RestoreCase(
                "stroke", g2 -> g2.setStroke(new BasicStroke(CHANGED_STROKE_WIDTH)), Graphics2D::getStroke),
            new RestoreCase(
                "transform", g2 -> g2.translate(CHANGED_OFFSET, CHANGED_OFFSET), Graphics2D::getTransform));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("restoreCases")
    void testPropertyChangedInTheScopeIsAsFoundAfterIt(RestoreCase testCase) {
        var image = new BufferedImage(CANVAS_SIZE, CANVAS_SIZE, BufferedImage.TYPE_INT_ARGB);
        var g2 = image.createGraphics();
        // A paint that is not a Color, which a save of the color alone would lose.
        g2.setPaint(new GradientPaint(0, 0, Color.RED, CANVAS_SIZE, CANVAS_SIZE, Color.BLUE));
        g2.setFont(new Font(Font.SERIF, Font.PLAIN, FOUND_FONT_SIZE));
        g2.setStroke(new BasicStroke(FOUND_STROKE_WIDTH));
        g2.translate(FOUND_OFFSET, FOUND_OFFSET);
        var found = testCase.read().apply(g2);

        try (var _ = GraphicsState.save(g2)) {
            testCase.change().accept(g2);
        }

        assertThat(testCase.read().apply(g2)).isEqualTo(found);
        g2.dispose();
    }
}
