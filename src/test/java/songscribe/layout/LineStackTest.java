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

import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.font.ReferenceInk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The baseline offsets and the height of a stack built from line boxes and gaps, stated from the
 * boxes alone.
 */
class LineStackTest extends UnitTest {

    private static final Offset<Double> TOLERANCE = within(1.0e-9);

    private static final double TALL_ABOVE_BASELINE_SS = 1.5;
    private static final double TALL_HEIGHT_SS = 2.0;
    private static final double SHORT_ABOVE_BASELINE_SS = 0.75;
    private static final double SHORT_HEIGHT_SS = 1.25;

    private static final ReferenceInk TALL_BOX = new ReferenceInk(TALL_ABOVE_BASELINE_SS, TALL_HEIGHT_SS);

    private static final ReferenceInk SHORT_BOX = new ReferenceInk(SHORT_ABOVE_BASELINE_SS, SHORT_HEIGHT_SS);

    private static final double GAP_SS = 0.5;

    private record StackCase(
        String description,
        ReferenceInk[] boxes,
        double gapBetweenSs,
        double[] expectedBaselinesSs,
        double expectedHeightSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<StackCase> stackCases() {
        return Stream.of(
            new StackCase("an empty stack has no height", new ReferenceInk[0], GAP_SS,
                new double[0], 0.0),
            new StackCase("one line sits its baseline below the top of its box",
                new ReferenceInk[] {TALL_BOX}, GAP_SS,
                new double[] {TALL_ABOVE_BASELINE_SS}, TALL_HEIGHT_SS),
            new StackCase("two lines with no gap stack box on box",
                new ReferenceInk[] {TALL_BOX, SHORT_BOX}, 0.0,
                new double[] {TALL_ABOVE_BASELINE_SS, TALL_HEIGHT_SS + SHORT_ABOVE_BASELINE_SS},
                TALL_HEIGHT_SS + SHORT_HEIGHT_SS),
            new StackCase("a gap lies between consecutive boxes",
                new ReferenceInk[] {TALL_BOX, SHORT_BOX, TALL_BOX}, GAP_SS,
                new double[] {
                    TALL_ABOVE_BASELINE_SS,
                    TALL_HEIGHT_SS + GAP_SS + SHORT_ABOVE_BASELINE_SS,
                    TALL_HEIGHT_SS + GAP_SS + SHORT_HEIGHT_SS + GAP_SS + TALL_ABOVE_BASELINE_SS},
                TALL_HEIGHT_SS + GAP_SS + SHORT_HEIGHT_SS + GAP_SS + TALL_HEIGHT_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stackCases")
    void testBaselinesAndHeightFollowTheBoxesAndGaps(StackCase testCase) {
        var stack = new LineStack();
        var baselinesSs = new double[testCase.boxes().length];

        for (var i = 0; i < baselinesSs.length; i++) {
            if (i > 0) {
                stack.addGap(testCase.gapBetweenSs());
            }

            baselinesSs[i] = stack.addLine(testCase.boxes()[i]);
        }

        assertThat(baselinesSs).containsExactly(testCase.expectedBaselinesSs(), TOLERANCE);
        assertThat(stack.heightSs()).isCloseTo(testCase.expectedHeightSs(), TOLERANCE);
    }
}
