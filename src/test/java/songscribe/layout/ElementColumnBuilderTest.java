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
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;
import songscribe.engraving.StemMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * Where the stem-side edge of a column lies against the tip of its note's stem.
 */
class ElementColumnBuilderTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    /** Far enough from the middle line that an unbeamed auto stem is longer than standard. */
    private static final int FAR_FROM_MIDDLE_POSITION = 10;

    private static final int OFF_MIDDLE_POSITION = 4;

    /** The staff positions of the notes of one row, and the direction their stems take. */
    private record StemCase(String description, int farPosition, int offPosition, Direction direction) {}

    private static Stream<StemCase> stemCases() {
        return Stream.of(
            new StemCase("up stems", FAR_FROM_MIDDLE_POSITION, OFF_MIDDLE_POSITION, Direction.UP),
            new StemCase("down stems", -FAR_FROM_MIDDLE_POSITION, -OFF_MIDDLE_POSITION, Direction.DOWN));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAnUnbeamedColumnsStemSideEdgeIsTheStoredStemTip(StemCase stemCase) {
        var note = quaver(stemCase.farPosition(), Stem.AUTO);
        assertThat(note.direction()).isEqualTo(stemCase.direction());
        var line = songOfLines(List.of(List.of(note))).getLine(0);

        var stemLayout = LineLayouts.layOut(line).getStemLayout(note);
        assertThat(stemLayout).as("the stem is laid out").isNotNull();
        var column = new ElementColumnBuilder(LineLayouts.LYRIC_MEASUREMENT).buildColumns(line).columns().getFirst();

        assertThat(stemSideEdgeYSs(column, note))
            .isCloseTo(stemLayout.tipYSs(note.direction()), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testABeamedColumnsStemSideEdgeIsAStemOfStandardLength(StemCase stemCase) {
        var notes =
            List.of(quaver(stemCase.farPosition(), Stem.AUTO), quaver(stemCase.offPosition(), Stem.AUTO));
        var line = beamedSong(notes).getLine(0);
        var columns = new ElementColumnBuilder(LineLayouts.LYRIC_MEASUREMENT).buildColumns(line).columns();

        for (var i = 0; i < notes.size(); i++) {
            var note = notes.get(i);
            assertThat(note.direction()).as("note %d", i).isEqualTo(stemCase.direction());
            var standardLenSs = StemMetrics.STEM_LENGTH_SS;
            var headYSs = note.getStaffPosition().toSs();
            var expectedTipYSs = note.direction().isUp() ? headYSs - standardLenSs : headYSs + standardLenSs;

            assertThat(stemSideEdgeYSs(columns.get(i), note)).as("note %d", i)
                .isCloseTo(expectedTipYSs, within(TOLERANCE_SS));
        }
    }

    private static double stemSideEdgeYSs(ElementColumn column, NoteElement note) {
        var band = column.absoluteBand();
        return note.direction().isUp() ? band.topSs() : band.bottomSs();
    }
}
