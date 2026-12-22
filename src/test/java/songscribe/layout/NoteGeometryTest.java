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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.NoteElement;
import songscribe.smufl.BBox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;

/**
 * The accidental of a note, against the space reserved for it and the ledger lines beside it.
 */
class NoteGeometryTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    /** Below the staff, so the note has ledger lines. */
    private static final int LEDGERED_POSITION = 8;

    private static final double LINE_LEFT_SS = -0.5;
    private static final double LINE_RIGHT_SS = 1.5;
    private static final double HEAD_LEFT_SS = 0.0;
    private static final double ACCIDENTAL_HALF_HEIGHT_SS = 1.0;
    private static final double OUTSIDE_ACCIDENTAL_SS = ACCIDENTAL_HALF_HEIGHT_SS + 0.5;

    /** Near enough to the head that midway between them is inside the ledger line. */
    private static final BBox NEAR_ACCIDENTAL = accidentalBox(-0.2);

    /** So far left that midway to the head is outside the ledger line. */
    private static final BBox FAR_ACCIDENTAL = accidentalBox(-2.0);

    private static final double NEAR_SHORTENED_LEFT_SS = -0.1;

    private record LedgerCase(
        String description,
        @Nullable BBox accidental,
        double yOffsetSs,
        double expectedLeftSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static BBox accidentalBox(double rightSs) {
        return new BBox(rightSs - 1, -ACCIDENTAL_HALF_HEIGHT_SS, rightSs, ACCIDENTAL_HALF_HEIGHT_SS);
    }

    private static Stream<LedgerCase> ledgerCases() {
        return Stream.of(
            new LedgerCase("above the accidental", NEAR_ACCIDENTAL, -OUTSIDE_ACCIDENTAL_SS, LINE_LEFT_SS),
            new LedgerCase("at its top edge", NEAR_ACCIDENTAL, -ACCIDENTAL_HALF_HEIGHT_SS,
                NEAR_SHORTENED_LEFT_SS),
            new LedgerCase("at its bottom edge", NEAR_ACCIDENTAL, ACCIDENTAL_HALF_HEIGHT_SS,
                NEAR_SHORTENED_LEFT_SS),
            new LedgerCase("below the accidental", NEAR_ACCIDENTAL, OUTSIDE_ACCIDENTAL_SS, LINE_LEFT_SS),
            new LedgerCase("an accidental too far to shorten", FAR_ACCIDENTAL, 0, LINE_LEFT_SS),
            new LedgerCase("a note that draws no accidental", null, 0, LINE_LEFT_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ledgerCases")
    void testALedgerLineBesideTheAccidentalStopsMidwayToTheHead(LedgerCase testCase) {
        var geometry = new NoteGeometry.LedgerLineGeometry(
            new NoteGeometry.LedgerExtentSs(LINE_LEFT_SS, LINE_RIGHT_SS), testCase.accidental(), HEAD_LEFT_SS);

        var extent = geometry.extentAtSs(testCase.yOffsetSs());

        assertThat(extent.leftSs()).isCloseTo(testCase.expectedLeftSs(), within(TOLERANCE_SS));
        assertThat(extent.rightSs()).isEqualTo(LINE_RIGHT_SS);
    }

    private static Stream<Arguments> accidentedNotes() {
        return Arrays.stream(Accidental.values()).flatMap(accidental -> Stream.of(
            Arguments.of("full-size", note(LEDGERED_POSITION, accidental)),
            Arguments.of("grace", graceQuaver(LEDGERED_POSITION, accidental))));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("accidentedNotes")
    void testTheDrawnAccidentalLiesInTheReservedSpaceAndShortensTheLedgerLines(String size, NoteElement note) {
        var box = AccidentalGeometry.drawnBoundsSs(note);
        assertThat(box).isNotNull();
        var ledgerLine = NoteGeometry.getLedgerLineGeometry(note).extentAtSs(0);

        assertThat(box.leftSs()).isGreaterThanOrEqualTo(NoteGeometry.inkLeftSs(note) - TOLERANCE_SS);
        assertThat(box.rightSs()).isLessThan(note.headBBoxSs().leftSs());
        assertThat(ledgerLine.leftSs()).isGreaterThan(box.rightSs());
    }

    private static double accidentalGapSs(NoteElement note) {
        var box = AccidentalGeometry.drawnBoundsSs(note);
        assertThat(box).isNotNull();

        return note.headBBoxSs().leftSs() - box.rightSs();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Accidental.class)
    void testAGraceAccidentalIsAsFarFromItsHeadAsAFullSizeOne(Accidental accidental) {
        assertThat(accidentalGapSs(graceQuaver(LEDGERED_POSITION, accidental)))
            .isCloseTo(accidentalGapSs(note(LEDGERED_POSITION, accidental)), within(TOLERANCE_SS));
    }
}
