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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.Stem;
import songscribe.engraving.StemMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.gliding;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverWithFall;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

class ElementColumnTest extends UnitTest {

    private static final int STAFF_POSITION = 4;

    /** Any height, for a neighbor that only has to end or begin at an edge of the flag. */
    private static final double NEIGHBOR_HEIGHT_SS = 1.0;

    /** Far enough from the middle line that an unbeamed auto stem is longer than standard. */
    private static final int FAR_FROM_MIDDLE_POSITION = 10;

    private static final int OFF_MIDDLE_POSITION = 4;

    /** With {@link #GLISSANDO_TARGET_POSITION}: two pitches with up stems and no ledger line. */
    private static final int GLISSANDO_SOURCE_POSITION = 4;

    private static final int GLISSANDO_TARGET_POSITION = 2;

    /** The staff positions of the notes of one row, and the direction their stems take. */
    private record StemCase(String description, int farPosition, int offPosition, Direction direction) {}

    private static Stream<StemCase> stemCases() {
        return Stream.of(
            new StemCase("up stems", FAR_FROM_MIDDLE_POSITION, OFF_MIDDLE_POSITION, Direction.UP),
            new StemCase("down stems", -FAR_FROM_MIDDLE_POSITION, -OFF_MIDDLE_POSITION, Direction.DOWN));
    }

    private enum Charge {
        NOTEHEAD,
        FULL
    }

    private record FacingCase(
        String description,
        Supplier<NoteElement> newNote,
        Function<VerticalBand, VerticalBand> neighborOfFlag,
        Charge charge) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static VerticalBand above(VerticalBand flag) {
        return new VerticalBand(flag.topSs() - NEIGHBOR_HEIGHT_SS, flag.topSs());
    }

    private static VerticalBand below(VerticalBand flag) {
        return new VerticalBand(flag.bottomSs(), flag.bottomSs() + NEIGHBOR_HEIGHT_SS);
    }

    static Stream<FacingCase> facingCases() {
        var up = new Stem.Forced(Direction.UP);
        Supplier<NoteElement> flagged = () -> quaver(STAFF_POSITION, up);

        return Stream.of(
            new FacingCase("neighbor that overlaps the flag", flagged, flag -> flag, Charge.FULL),
            new FacingCase("neighbor that only touches the flag from above", flagged,
                ElementColumnTest::above, Charge.NOTEHEAD),
            new FacingCase("neighbor that only touches the flag from below", flagged,
                ElementColumnTest::below, Charge.NOTEHEAD),
            new FacingCase("clear neighbor of a column that dots widen",
                () -> noteOfType(ElementType.QUAVER, STAFF_POSITION, up, Dots.ONE),
                ElementColumnTest::below, Charge.FULL),
            new FacingCase("clear neighbor of a column that a fall widens",
                () -> quaverWithFall(STAFF_POSITION, up), ElementColumnTest::below, Charge.FULL));
    }

    @ParameterizedTest
    @MethodSource("facingCases")
    void testAFlagIsChargedToANeighborOnlyWhereItOverlapsItOrTheColumnIsWidened(FacingCase facingCase) {
        var note = facingCase.newNote().get();
        var column = LineLayouts.bareColumn(note);
        var flagBoundsSs = assertNonNull(StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED));
        var flag = new VerticalBand(flagBoundsSs.topSs(), flagBoundsSs.bottomSs())
            .shiftedBy(column.getPositionSs());

        assertThat(column.getRightExtentSs())
            .as("the column reaches past the notehead")
            .isGreaterThan(column.getNoteheadWidthSs());

        var expectedSs = facingCase.charge() == Charge.FULL
            ? column.getRightExtentSs()
            : column.getNoteheadWidthSs();

        assertThat(column.getRightExtentFacingSs(facingCase.neighborOfFlag().apply(flag)))
            .isCloseTo(expectedSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAnUnbeamedColumnsStemSideEdgeIsTheStoredStemTip(StemCase stemCase) {
        var note = quaver(stemCase.farPosition(), Stem.AUTO);
        assertThat(note.direction()).isEqualTo(stemCase.direction());
        var line = songOfLines(List.of(List.of(note))).getLine(0);

        var stemLayout = LineLayouts.layOut(line).requireStemLayout(note);
        var column = LineLayouts.columnsOf(line).columns().getFirst();

        assertThat(stemSideEdgeYSs(column, note))
            .isCloseTo(stemLayout.tipYSs(), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testABeamedColumnsStemSideEdgeIsAStemOfStandardLength(StemCase stemCase) {
        var notes =
            List.of(quaver(stemCase.farPosition(), Stem.AUTO), quaver(stemCase.offPosition(), Stem.AUTO));
        var line = beamedSong(notes).getLine(0);
        var columns = LineLayouts.columnsOf(line).columns();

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

    @Test
    void testADragOntoThePitchOfTheOtherNoteOfAGlissandoDoesNotMoveTheNotes() {
        var line = LineLayouts.overfullSong(
            fillerCount -> songOfLines(LineLayouts.withFillersBehind(
                List.of(gliding(note(GLISSANDO_SOURCE_POSITION)), note(GLISSANDO_TARGET_POSITION)),
                fillerCount)), 0).getLine(0);
        var first = line.noteAt(0);
        var second = line.noteAt(1);
        var distanceBeforeSs = overfullDistanceSs(line, first, second);

        ProvisionalPitchShift.of(List.of(second)).moveBy(GLISSANDO_SOURCE_POSITION - GLISSANDO_TARGET_POSITION);

        assertThat(first.hasGlissando()).as("the glissando stays during the drag").isTrue();
        assertThat(overfullDistanceSs(line, first, second)).isCloseTo(distanceBeforeSs, within(TOLERANCE_SS));
    }

    /** On a line that overflows, every gap is at the least length that spacing allows. */
    private static double overfullDistanceSs(Line line, NoteElement first, NoteElement second) {
        var layout = LineLayouts.layOut(line);

        assertThat(layout.overflowsStaffWidth()).as("the line overflows").isTrue();

        return layout.getElementXSs(second) - layout.getElementXSs(first);
    }

    private static double stemSideEdgeYSs(ElementColumn column, NoteElement note) {
        var band = column.absoluteBand();
        return note.direction().isUp() ? band.topSs() : band.bottomSs();
    }
}
