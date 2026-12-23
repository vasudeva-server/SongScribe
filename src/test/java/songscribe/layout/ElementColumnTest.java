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

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverWithFall;

class ElementColumnTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    private static final int STAFF_POSITION = 4;

    /** Any height, for a neighbor that only has to end or begin at an edge of the flag. */
    private static final double NEIGHBOR_HEIGHT_SS = 1.0;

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
        var column = offLineColumn(note);
        var flagBoundsSs = Objects.requireNonNull(StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED));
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

    @ParameterizedTest
    @EnumSource(ElementType.class)
    void testAColumnsNoteheadCenterIsTheOneThatMarksAreCenteredOn(ElementType type) {
        // A key change on no line has a width only when it knows the key that it changes from.
        var element = type == ElementType.KEY_CHANGE
            ? KeyChangeElement.forMeasurement(Key.FOUR_SHARPS, Key.NO_ACCIDENTALS)
            : elementOf(type);

        assertThat(offLineColumn(element).getNoteheadCenterXSs())
            .isCloseTo(NoteGeometry.getNoteheadCenterXSs(element), within(TOLERANCE_SS));
    }

    private static ElementColumn offLineColumn(StaffElement element) {
        return new ElementColumnBuilder(LineLayouts.LYRIC_MEASUREMENT).buildOffLineColumn(element);
    }
}
