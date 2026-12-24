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

package songscribe.layout;

import java.awt.Font;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The ink of the squiggle's centerline, stroked as the contract states, against the width of the
 * text it sits under.
 */
class AnnotationSquiggleTest extends UnitTest {

    // BasicStroke draws a round cap or join as cubic Béziers, which stray from the true circle by
    // a few parts in 10,000 of the stroke width.
    private static final double TOLERANCE_SS = 1.0e-4;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private static final double STROKE_WIDTH_SS = AnnotationSquiggle.STROKE.getLineWidth();

    private static final int FONT_SIZE_DOC_PX = 14;

    private static final int TINY_FONT_SIZE_DOC_PX = 1;

    private enum Breadth { WIDER_THAN_THE_STROKE, NARROWER_THAN_THE_STROKE }

    private record SquiggleCase(String text, int fontSizeDocPx, Breadth breadth) {}

    private static Stream<SquiggleCase> squiggleCases() {
        return Stream.of(
            new SquiggleCase("Fine", FONT_SIZE_DOC_PX, Breadth.WIDER_THAN_THE_STROKE),
            new SquiggleCase("poco a poco crescendo", FONT_SIZE_DOC_PX, Breadth.WIDER_THAN_THE_STROKE),
            new SquiggleCase("Chorus\nmuch slower", FONT_SIZE_DOC_PX, Breadth.WIDER_THAN_THE_STROKE),
            new SquiggleCase("i", TINY_FONT_SIZE_DOC_PX, Breadth.NARROWER_THAN_THE_STROKE));
    }

    @ParameterizedTest
    @MethodSource("squiggleCases")
    void testTheInkSpansTheBlockOrOneStrokeAndReachesItsDepthWhereWiderThanTheStroke(SquiggleCase testCase) {
        var block = TextBlock.forAnnotation(
            Annotation.of(testCase.text(), Annotation.DEFAULT_ALIGNMENT, Direction.DOWN),
            new Font(Font.SERIF, Font.PLAIN, testCase.fontSizeDocPx()));
        var ink = AnnotationSquiggle.STROKE
            .createStrokedShape(AnnotationSquiggle.centerline(block))
            .getBounds2D();
        var baselineYSs = block.lastBaselineOffsetSs();
        var narrower = testCase.breadth() == Breadth.NARROWER_THAN_THE_STROKE;

        assertThat(block.widthSs() < STROKE_WIDTH_SS)
            .describedAs("the text reaches the case")
            .isEqualTo(narrower);
        assertThat(ink.getMinX()).isCloseTo(0.0, TOLERANCE);
        assertThat(ink.getMaxX()).isCloseTo(narrower ? STROKE_WIDTH_SS : block.widthSs(), TOLERANCE);
        assertThat(ink.getMinY()).isGreaterThan(baselineYSs);

        var depthYSs = baselineYSs + AnnotationSquiggle.depthBelowBaselineSs();

        // A narrow squiggle can end before the wave reaches its trough.
        if (narrower) {
            assertThat(ink.getMaxY()).isLessThanOrEqualTo(depthYSs + TOLERANCE_SS);
        } else {
            assertThat(ink.getMaxY()).isCloseTo(depthYSs, TOLERANCE);
        }
    }
}
