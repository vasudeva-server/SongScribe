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

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

class StaffSpacingTest extends UnitTest {

    /** Far enough from the staff that the note reaches past it, above or below. */
    private static final int FAR_STAFF_POSITION = 10;

    private static final int HIGH = -FAR_STAFF_POSITION;

    private static final int LOW = FAR_STAFF_POSITION;

    private static final int MIDDLE = 0;

    private record SongCase(String description, List<Integer> staffPositionOfEachLine) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<SongCase> songs() {
        return Stream.of(
            song("one line", HIGH),
            song("lines alike", MIDDLE, MIDDLE, MIDDLE),
            song("the far pair is the first", LOW, HIGH, MIDDLE),
            song("the far pair is the last", MIDDLE, LOW, HIGH),
            song("content above the first line", HIGH, MIDDLE, MIDDLE),
            song("content below the last line", MIDDLE, MIDDLE, LOW));
    }

    private static SongCase song(String description, Integer... staffPositions) {
        return new SongCase(description, Arrays.asList(staffPositions));
    }

    private static List<LayoutResult> layOutLines(SongCase songCase) {
        var song = buildSong(songCase.staffPositionOfEachLine().stream()
            .<LineBuilder>map(staffPosition -> line -> line.append(note(staffPosition)))
            .toArray(LineBuilder[]::new));

        return IntStream.range(0, song.lineCount())
            .mapToObj(i -> LineLayouts.layOut(song.getLine(i)))
            .toList();
    }

    private static double midlineYSs(StaffSpacing spacing, List<LayoutResult> layouts, int lineIndex) {
        return spacing.lineTop(lineIndex).value() + layouts.get(lineIndex).paintAboveMidlineSs();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testMidlinesAreTheSmallestUniformDistanceThatKeepsEveryPairClear(SongCase songCase) {
        var layouts = layOutLines(songCase);
        var spacing = StaffSpacing.of(layouts);
        var requiredSs = IntStream.range(0, layouts.size() - 1)
            .mapToDouble(i -> {
                var upper = layouts.get(i);
                var lower = layouts.get(i + 1);

                return Math.max(
                    upper.belowMidlineSs() + StaffSpacing.INTER_LINE_GAP_SS + lower.aboveMidlineSs(),
                    upper.paintBelowMidlineSs() + lower.paintAboveMidlineSs());
            })
            .max();

        for (var i = 1; i < layouts.size(); i++) {
            assertThat(midlineYSs(spacing, layouts, i) - midlineYSs(spacing, layouts, i - 1))
                .isCloseTo(requiredSs.orElseThrow(), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testLinesSpanTheirPaintExtentsFromTheTopOfTheFirstToTheBottomOfTheLast(SongCase songCase) {
        var layouts = layOutLines(songCase);
        var spacing = StaffSpacing.of(layouts);
        var last = layouts.size() - 1;

        assertThat(spacing.lineTop(0).value()).isCloseTo(0, within(TOLERANCE_SS));

        for (var i = 0; i <= last; i++) {
            assertThat(spacing.lineHeight(i)).isEqualTo(layouts.get(i).paintLineHeightSs());
        }

        assertThat(spacing.totalHeight().value())
            .isCloseTo(spacing.lineTop(last).value() + spacing.lineHeight(last).value(), within(TOLERANCE_SS));
    }
}
