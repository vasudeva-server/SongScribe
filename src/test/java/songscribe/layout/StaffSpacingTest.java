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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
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

    /** How much farther apart than each limit requires two adjacent lines are; 0 where the limit is met exactly. */
    private record Slack(double contentGapSs, double paintExtentsSs) {

        boolean meetsContentGap() {
            return Math.abs(contentGapSs) <= TOLERANCE_SS;
        }

        boolean meetsPaintExtents() {
            return Math.abs(paintExtentsSs) <= TOLERANCE_SS;
        }
    }

    private static List<Slack> slackOfEachPair(StaffSpacing spacing, List<LayoutResult> layouts) {
        var pitchSs = spacing.midlinePitch().value();

        return IntStream.range(1, layouts.size())
            .mapToObj(i -> {
                var contentSs = layouts.get(i - 1).belowMidlineSs() + layouts.get(i).aboveMidlineSs();
                var paintExtentsSs =
                    spacing.paintBelowMidline(i - 1).value() + spacing.paintAboveMidline(i).value();

                return new Slack(
                    pitchSs - contentSs - StaffSpacing.INTER_LINE_GAP_SS,
                    pitchSs - paintExtentsSs);
            })
            .toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testThePitchIsTheSmallestDistanceThatKeepsEveryPairClear(SongCase songCase) {
        var layouts = layOutLines(songCase);
        var slacks = slackOfEachPair(StaffSpacing.of(layouts), layouts);

        assertThat(slacks).allSatisfy(slack -> {
            assertThat(slack.contentGapSs()).isGreaterThanOrEqualTo(-TOLERANCE_SS);
            assertThat(slack.paintExtentsSs()).isGreaterThanOrEqualTo(-TOLERANCE_SS);
        });
        assertThat(slacks).anyMatch(slack -> slack.meetsContentGap() || slack.meetsPaintExtents());
    }

    @Test
    void testSongsIncludeOneHeldByTheContentGapAndOneHeldByThePaintExtents() {
        var slacksOfEachSong = songs()
            .map(songCase -> {
                var layouts = layOutLines(songCase);

                return slackOfEachPair(StaffSpacing.of(layouts), layouts);
            })
            .toList();

        assertThat(slacksOfEachSong).anyMatch(slacks ->
            slacks.stream().anyMatch(Slack::meetsContentGap)
                && slacks.stream().noneMatch(Slack::meetsPaintExtents));
        assertThat(slacksOfEachSong).anyMatch(slacks ->
            slacks.stream().anyMatch(Slack::meetsPaintExtents)
                && slacks.stream().noneMatch(Slack::meetsContentGap));
    }
}
