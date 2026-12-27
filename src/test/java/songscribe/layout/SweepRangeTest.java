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

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineNotLastInItsSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;

class SweepRangeTest extends UnitTest {

    private static final int STAFF_POSITION = 3;

    /** Less than the distance between the ink of two neighbors, or between an edge of ink and its origin. */
    private static final double NUDGE_SS = 0.01;

    /** Farther than any line reaches. */
    private static final double FAR_SS = 1000.0;

    /** The band from one X to another, and the columns that it touches. */
    private record TouchCase(
        String description, ToDoubleFunction<LineColumns> anchorSs, ToDoubleFunction<LineColumns> leadSs,
        @Nullable ElementRange touched) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<TouchCase> touchCases() {
        return Stream.of(
            new TouchCase("a band that ends on the accidental of a note",
                columns -> leftEdgeXSs(columns, 1) - NUDGE_SS,
                columns -> leftEdgeXSs(columns, 1) + NUDGE_SS,
                ElementRange.single(1)),
            new TouchCase("a band that starts on the dot of a note",
                columns -> rightEdgeXSs(columns, 2) - NUDGE_SS,
                columns -> rightEdgeXSs(columns, 2) + NUDGE_SS,
                ElementRange.single(2)),
            new TouchCase("a band between two columns",
                columns -> rightEdgeXSs(columns, 0) + NUDGE_SS,
                columns -> leftEdgeXSs(columns, 1) - NUDGE_SS,
                null),
            new TouchCase("a band dragged leftward over two notes",
                columns -> leftEdgeXSs(columns, 2) + NUDGE_SS,
                columns -> rightEdgeXSs(columns, 1) - NUDGE_SS,
                new ElementRange(1, 2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("touchCases")
    void testABandTouchesTheColumnsWhoseInkItReaches(TouchCase touchCase) {
        var layout = LineLayouts.layOut(threeNotes());
        var columns = layout.lineColumns();
        var range = SweepRange.from(layout);

        assertThat(range).isNotNull();

        var band = range.band(touchCase.anchorSs().applyAsDouble(columns), touchCase.leadSs().applyAsDouble(columns));

        assertThat(band.overlapping()).isEqualTo(touchCase.touched());
    }

    @Test
    void testAnEndInsideTheLimitsStaysAtTheMousePositionInEitherOrder() {
        var layout = LineLayouts.layOut(threeNotes());
        var columns = layout.lineColumns();
        var range = SweepRange.from(layout);
        var leftXSs = leftEdgeXSs(columns, 0) + NUDGE_SS;
        var rightXSs = leftEdgeXSs(columns, 1) + NUDGE_SS;

        assertThat(range).isNotNull();

        assertThat(List.of(range.band(leftXSs, rightXSs), range.band(rightXSs, leftXSs))).allSatisfy(band -> {
            assertThat(band.leftSs().value()).isEqualTo(leftXSs);
            assertThat(band.rightSs().value()).isEqualTo(rightXSs);
        });
    }

    @Test
    void testABandReachesFromTheStaffHeaderToTheEndOfTheStaff() {
        var line = threeNotes();
        var layout = LineLayouts.layOut(line);
        var range = SweepRange.from(layout);

        assertThat(range).isNotNull();

        var band = range.band(-FAR_SS, FAR_SS);

        assertThat(band.leftSs().value())
            .isGreaterThan(layout.staffHeader().rightEdgeXSs())
            .isLessThan(leftEdgeXSs(layout.lineColumns(), 0));
        assertThat(band.rightSs().value()).isEqualTo(line.getSong().getLineWidthSs().value());
    }

    @Test
    void testTheSongsTerminalIsNeverSweptAndEndsTheReachOfABand() {
        var line = buildSong(draft -> {
            draft.append(crotchet());
            draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE));
        }).getLine(0);
        var layout = LineLayouts.layOut(line);
        var range = SweepRange.from(layout);

        assertThat(range).isNotNull();

        var band = range.band(-FAR_SS, FAR_SS);

        assertThat(band.rightSs().value())
            .isEqualTo(layout.requireElementColumn(line.getElement(1)).getLeftEdgeXSs());
        assertThat(band.overlapping()).isEqualTo(ElementRange.single(0));
    }

    static Stream<Line> linesWithNothingToSweep() {
        return Stream.of(
            lineNotLastInItsSong(draft -> {}),
            buildSong(draft -> draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE))).getLine(0));
    }

    @ParameterizedTest
    @MethodSource("linesWithNothingToSweep")
    void testALineWithNothingToSweepHasNoRange(Line line) {
        assertThat(SweepRange.from(LineLayouts.layOut(line))).isNull();
    }

    /** A crotchet, a sharpened crotchet and a dotted crotchet. */
    private static Line threeNotes() {
        return lineNotLastInItsSong(draft -> {
            draft.append(crotchet());
            draft.append(note(STAFF_POSITION, Accidental.SHARP));
            draft.append(noteOfType(ElementType.CROTCHET, STAFF_POSITION, Stem.AUTO, Dots.ONE));
        });
    }

    private static double leftEdgeXSs(LineColumns columns, int index) {
        return columns.columns().get(index).getLeftEdgeXSs();
    }

    private static double rightEdgeXSs(LineColumns columns, int index) {
        return columns.columns().get(index).getRightEdgeXSs();
    }
}
