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

import java.awt.geom.Rectangle2D;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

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

    private static final double NARROW_WIDTH_SS = STROKE_WIDTH_SS / 2;

    private static final double SHORT_WORD_WIDTH_SS = 1.0;

    private static final double MID_PERIOD_WIDTH_SS = 2.7;

    private static final double LONG_PHRASE_WIDTH_SS = 10.0;

    private static Stream<Double> widthsHoldingATroughSs() {
        return Stream.of(SHORT_WORD_WIDTH_SS, MID_PERIOD_WIDTH_SS, LONG_PHRASE_WIDTH_SS);
    }

    private static Rectangle2D inkOf(double widthSs) {
        return AnnotationSquiggle.STROKE
            .createStrokedShape(AnnotationSquiggle.centerline(widthSs))
            .getBounds2D();
    }

    @ParameterizedTest(name = "{0} ss")
    @MethodSource("widthsHoldingATroughSs")
    void testTheInkSpansTheTextWidthBelowTheBaselineToTheFullDepth(double widthSs) {
        var ink = inkOf(widthSs);

        assertThat(ink.getMinX()).isCloseTo(0.0, TOLERANCE);
        assertThat(ink.getMaxX()).isCloseTo(widthSs, TOLERANCE);
        assertThat(ink.getMinY()).isPositive();
        assertThat(ink.getMaxY()).isCloseTo(AnnotationSquiggle.depthBelowBaselineSs(), TOLERANCE);
    }

    @Test
    void testTextNarrowerThanTheStrokeGetsInkOneStrokeWide() {
        var ink = inkOf(NARROW_WIDTH_SS);

        assertThat(ink.getMinX()).isCloseTo(0.0, TOLERANCE);
        assertThat(ink.getMaxX()).isCloseTo(STROKE_WIDTH_SS, TOLERANCE);
        assertThat(ink.getMinY()).isPositive();
        assertThat(ink.getMaxY()).isLessThanOrEqualTo(AnnotationSquiggle.depthBelowBaselineSs());
    }
}
