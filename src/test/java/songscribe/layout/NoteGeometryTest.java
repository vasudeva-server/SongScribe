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
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The accidental of a note, against the space reserved for it and the ledger lines beside it.
 */
class NoteGeometryTest extends UnitTest {

    /** Below the staff, so the note has ledger lines. */
    private static final int LEDGERED_POSITION = 8;

    private static final double LINE_LEFT_SS = -0.5;
    private static final double LINE_RIGHT_SS = 1.5;
    private static final double HEAD_LEFT_SS = 0.0;
    private static final double ACCIDENTAL_HALF_HEIGHT_SS = 1.0;
    private static final double BEYOND_ACCIDENTAL_SS = 0.5;
    private static final double OUTSIDE_ACCIDENTAL_SS = ACCIDENTAL_HALF_HEIGHT_SS + BEYOND_ACCIDENTAL_SS;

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

    private enum NoteSize {
        FULL_SIZE,
        GRACE
    }

    private record NoteCase(NoteSize size, @Nullable Accidental accidental) {

        NoteElement build() {
            return switch (size) {
                case FULL_SIZE -> note(LEDGERED_POSITION, accidental);
                case GRACE -> accidental == null
                    ? graceQuaver(LEDGERED_POSITION)
                    : graceQuaver(LEDGERED_POSITION, accidental);
            };
        }

        @Override
        public String toString() {
            return size + " " + (accidental == null ? "with no accidental" : accidental);
        }
    }

    private static Stream<NoteCase> accidentedNotes() {
        return Arrays.stream(NoteSize.values()).flatMap(size ->
            Arrays.stream(Accidental.values()).map(accidental -> new NoteCase(size, accidental)));
    }

    private static Stream<NoteCase> notesWithAndWithoutAnAccidental() {
        return Stream.concat(
            accidentedNotes(),
            Arrays.stream(NoteSize.values()).map(size -> new NoteCase(size, null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("accidentedNotes")
    void testALedgerLineAtTheHeightOfTheAccidentalStopsMidwayToTheHead(NoteCase testCase) {
        var note = testCase.build();
        var box = AccidentalGeometry.drawnBoundsSs(note);
        assertThat(box).isNotNull();
        var geometry = NoteGeometry.getLedgerLineGeometry(note);
        var midwaySs = (box.rightSs() + note.headBBoxSs().leftSs()) / 2;

        assertThat(geometry.extentAtSs((box.topSs() + box.bottomSs()) / 2).leftSs())
            .isCloseTo(midwaySs, within(TOLERANCE_SS));
        assertThat(geometry.extentAtSs(box.topSs() - BEYOND_ACCIDENTAL_SS).leftSs()).isLessThan(midwaySs);
        assertThat(geometry.extentAtSs(box.bottomSs() + BEYOND_ACCIDENTAL_SS).leftSs()).isLessThan(midwaySs);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notesWithAndWithoutAnAccidental")
    void testTheInkStartsAtTheHeadOrTheAccidentalWhicheverReachesFurtherLeft(NoteCase testCase) {
        var note = testCase.build();
        var box = AccidentalGeometry.drawnBoundsSs(note);
        var headLeftSs = note.headBBoxSs().leftSs();
        var expectedLeftSs = box == null ? headLeftSs : Math.min(headLeftSs, box.leftSs());

        assertThat(box == null).isEqualTo(testCase.accidental() == null);
        assertThat(NoteGeometry.inkLeftSs(note)).isCloseTo(expectedLeftSs, within(TOLERANCE_SS));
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
