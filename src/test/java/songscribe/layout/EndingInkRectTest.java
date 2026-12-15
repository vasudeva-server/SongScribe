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

package songscribe.layout;

import java.awt.geom.Rectangle2D;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.endingOver;

/**
 * The box of a placed ending, {@link LayoutResult.DecorationLayout#inkRectSs}, is the drawn box of
 * its two brackets, with nothing added.
 */
class EndingInkRectTest extends UnitTest {

    private static final Offset<Double> TOLERANCE = within(0.0001);

    /** @param notation a line that the ending covers from its first element to its last */
    private record EndingCase(String description, String notation, boolean secondBracketClosed) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<EndingCase> endingCases() {
        return Stream.of(
            new EndingCase("the second bracket has a closing stroke", "N :| N F", true),
            new EndingCase("the second bracket has no closing stroke", "N :| N N", false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testTheBoxOfAPlacedEndingIsExactlyTheInkOfItsTwoBrackets(EndingCase testCase) {
        var volta = placedEnding(testCase.notation());
        assertThat(volta.brackets().second().hasClosingStroke()).isEqualTo(testCase.secondBracketClosed());

        var boxSs = volta.inkRectSs();
        var inkSs = inkOfBothBracketsSs(volta);

        // The box contains every region when its four edges are those of their union.
        assertThat(boxSs.getMinX()).as("left edge").isCloseTo(inkSs.getMinX(), TOLERANCE);
        assertThat(boxSs.getMaxX()).as("right edge").isCloseTo(inkSs.getMaxX(), TOLERANCE);
        assertThat(boxSs.getMinY()).as("top edge").isCloseTo(inkSs.getMinY(), TOLERANCE);
        assertThat(boxSs.getMaxY()).as("bottom edge").isCloseTo(inkSs.getMaxY(), TOLERANCE);
    }

    private static LayoutResult.DecorationLayout.Volta placedEnding(String notation) {
        var song = compactSong(Key.NO_ACCIDENTALS, notation);
        var line = song.getLine(0);
        var wholeLine = new ElementRange(0, line.elementCount() - 1);
        var ending = addWithoutTracking(song, () -> endingOver(line, wholeLine));
        var volta = LineLayouts.layOut(line).decorationLayouts().endings().get(ending);
        assertThat(volta).isNotNull();

        return volta;
    }

    private static Rectangle2D inkOfBothBracketsSs(LayoutResult.DecorationLayout.Volta volta) {
        var anchorXSs = volta.brackets().first().x1Ss();

        return Stream.of(BracketRange.Bracket.values())
            .flatMap(slot -> {
                var bracket = volta.brackets().get(slot);

                return EndingBracketGeometry.computeCollisionRegions(
                    bracket, slot, bracket.x1Ss() - anchorXSs).stream();
            })
            .<Rectangle2D>map(region -> new Rectangle2D.Double(
                anchorXSs + region.xOffsetSs(), volta.ySs() + region.yOffsetSs(),
                region.widthSs(), region.heightSs()))
            .reduce(Rectangle2D::createUnion)
            .orElseThrow();
    }
}
