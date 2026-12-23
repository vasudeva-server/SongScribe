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
import java.awt.geom.Rectangle2D;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
    private static final Offset<Double> TOLERANCE = within(1.0e-4);

    private static final double STROKE_WIDTH_SS = AnnotationSquiggle.STROKE.getLineWidth();

    private static final int FONT_SIZE_DOC_PX = 14;

    private static final int TINY_FONT_SIZE_DOC_PX = 1;

    private static TextBlock block(String text, int fontSizeDocPx) {
        return TextBlock.forAnnotation(
            Annotation.of(text, Annotation.DEFAULT_ALIGNMENT, Direction.DOWN),
            new Font(Font.SERIF, Font.PLAIN, fontSizeDocPx));
    }

    private static Rectangle2D inkOf(TextBlock block) {
        return AnnotationSquiggle.STROKE
            .createStrokedShape(AnnotationSquiggle.centerline(block))
            .getBounds2D();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Fine", "poco a poco crescendo", "Chorus\nmuch slower"})
    void testTheInkSpansTheBlockBelowItsLastBaselineToTheFullDepth(String text) {
        var block = block(text, FONT_SIZE_DOC_PX);
        var ink = inkOf(block);
        var baselineYSs = block.lastBaselineOffsetSs();

        assertThat(ink.getMinX()).isCloseTo(0.0, TOLERANCE);
        assertThat(ink.getMaxX()).isCloseTo(block.widthSs(), TOLERANCE);
        assertThat(ink.getMinY()).isGreaterThan(baselineYSs);
        assertThat(ink.getMaxY())
            .isCloseTo(baselineYSs + AnnotationSquiggle.depthBelowBaselineSs(), TOLERANCE);
    }

    @Test
    void testABlockNarrowerThanTheStrokeGetsInkOneStrokeWide() {
        var block = block("i", TINY_FONT_SIZE_DOC_PX);
        var ink = inkOf(block);
        var baselineYSs = block.lastBaselineOffsetSs();

        assertThat(block.widthSs()).isLessThan(STROKE_WIDTH_SS);
        assertThat(ink.getMinX()).isCloseTo(0.0, TOLERANCE);
        assertThat(ink.getMaxX()).isCloseTo(STROKE_WIDTH_SS, TOLERANCE);
        assertThat(ink.getMinY()).isGreaterThan(baselineYSs);
        assertThat(ink.getMaxY())
            .isLessThanOrEqualTo(baselineYSs + AnnotationSquiggle.depthBelowBaselineSs());
    }
}
