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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LyricWidthsTest extends UnitTest {

    private static final double SPACE_WIDTH_SS = 1;

    private static final double HYPHEN_WIDTH_SS = 4;

    private static final double GAP_LEFT_SS = 10;

    private static final double TOLERANCE_SS = 1e-9;

    private static final LyricWidths WIDTHS = new LyricWidths(SPACE_WIDTH_SS, HYPHEN_WIDTH_SS);

    /**
     * @param cells the width of the gap in hyphen cells
     */
    private record GapCase(String description, double cells, int expectedCount) {

        Footprint gap() {
            return new Footprint(GAP_LEFT_SS, cells * WIDTHS.hyphenCellWidthSs());
        }
    }

    private static Stream<GapCase> gapCases() {
        return Stream.of(
            new GapCase("an empty gap", 0, 1),
            new GapCase("a gap narrower than one cell", 0.5, 1),
            new GapCase("a gap of one cell", 1, 1),
            new GapCase("a gap just short of two cells", 1.99, 1),
            new GapCase("a gap of two cells", 2, 2),
            new GapCase("a gap of three cells and a part", 3.5, 3));
    }

    private static Stream<GapCase> multipleHyphenGapCases() {
        return gapCases().filter(testCase -> testCase.expectedCount() > 1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("gapCases")
    void testAGapHoldsOneHyphenForEachWholeCellAndAtLeastOne(GapCase testCase) {
        assertThat(WIDTHS.spreadHyphenXSs(testCase.gap())).hasSize(testCase.expectedCount());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("multipleHyphenGapCases")
    void testTheInkCentersOfAdjacentHyphensAreOneCellApart(GapCase testCase) {
        var xSs = WIDTHS.spreadHyphenXSs(testCase.gap());

        for (var i = 1; i < xSs.size(); i++) {
            assertThat(xSs.get(i) - xSs.get(i - 1))
                .isCloseTo(WIDTHS.hyphenCellWidthSs(), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("gapCases")
    void testTheHyphensAreCenteredInTheirGap(GapCase testCase) {
        var gap = testCase.gap();
        var xSs = WIDTHS.spreadHyphenXSs(gap);
        var firstCenterXSs = xSs.getFirst() + HYPHEN_WIDTH_SS / 2;
        var lastCenterXSs = xSs.getLast() + HYPHEN_WIDTH_SS / 2;

        assertThat(firstCenterXSs - gap.xSs())
            .isCloseTo(gap.rightXSs() - lastCenterXSs, within(TOLERANCE_SS));
    }
}
