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

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.engraving.EngravingConstants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;

/**
 * The box of a placed ending, {@link DecorationLayout#inkRectSs}, is the drawn box of
 * its two brackets, with nothing added.
 */
class EndingInkRectTest extends UnitTest {

    private static final Offset<Double> TOLERANCE = within(LineLayouts.TOLERANCE_SS);

    /** @param notation a line that the ending covers from its first element to its last */
    private record EndingCase(String description, String notation, BracketRange.Closure secondBracketClosure) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<EndingCase> endingCases() {
        return Stream.of(
            new EndingCase(
                "the second bracket has a closing stroke", "N :| N F", BracketRange.Closure.CLOSED),
            new EndingCase(
                "the second bracket has no closing stroke", "N :| N N", BracketRange.Closure.OPEN));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testTheBoxOfAPlacedEndingIsExactlyTheInkOfItsTwoBrackets(EndingCase testCase) {
        var volta = placedEnding(testCase.notation());
        assertThat(volta.brackets().second().closure()).isEqualTo(testCase.secondBracketClosure());

        var boxSs = volta.inkRectSs();
        var inkSs = drawnInkOfBothBracketsSs(volta);

        assertThat(boxSs.getMinX()).as("left edge").isCloseTo(inkSs.getMinX(), TOLERANCE);
        assertThat(boxSs.getMaxX()).as("right edge").isCloseTo(inkSs.getMaxX(), TOLERANCE);
        assertThat(boxSs.getMinY()).as("top edge").isCloseTo(inkSs.getMinY(), TOLERANCE);
        assertThat(boxSs.getMaxY()).as("bottom edge").isCloseTo(inkSs.getMaxY(), TOLERANCE);
    }

    private static DecorationLayout.Volta placedEnding(String notation) {
        var song = compactSong(Key.NO_ACCIDENTALS, notation);
        var line = song.getLine(0);
        var wholeLine = new ElementRange(0, line.elementCount() - 1);
        var ending = addInEdit(song, () -> endingOver(line, wholeLine));
        var volta = LineLayouts.layOut(line).decorationLayouts().endings().get(ending);
        assertThat(volta).isNotNull();

        return volta;
    }

    private static Rectangle2D drawnInkOfBothBracketsSs(DecorationLayout.Volta volta) {
        var brackets = volta.brackets();
        var armYSs = volta.armPathYSs();

        return inkOfBracketSs(brackets.first(), armYSs).createUnion(inkOfBracketSs(brackets.second(), armYSs));
    }

    private static Rectangle2D inkOfBracketSs(BracketRange bracket, double armYSs) {
        var pathSs = bracket.pathSs();

        return IntStream.range(1, pathSs.length)
            .mapToObj(end -> inkOfSegmentSs(pathSs[end - 1], pathSs[end], armYSs))
            .reduce(Rectangle2D::createUnion)
            .orElseThrow();
    }

    /**
     * The ink widens only across the segment, so that it ends exactly at a free end of the path. A
     * corner needs nothing more, because the segment it joins widens the other way.
     */
    private static Rectangle2D inkOfSegmentSs(Point2D startSs, Point2D endSs, double armYSs) {
        var segmentSs = new Rectangle2D.Double();
        segmentSs.setFrameFromDiagonal(startSs.getX(), startSs.getY() + armYSs, endSs.getX(), endSs.getY() + armYSs);

        var halfStrokeSs = EngravingConstants.VOLTA_BRACKET_SS / 2;
        var isLeg = segmentSs.getWidth() == 0;
        var widenXSs = isLeg ? halfStrokeSs : 0;
        var widenYSs = isLeg ? 0 : halfStrokeSs;

        return new Rectangle2D.Double(
            segmentSs.getX() - widenXSs, segmentSs.getY() - widenYSs,
            segmentSs.getWidth() + widenXSs * 2, segmentSs.getHeight() + widenYSs * 2);
    }
}
