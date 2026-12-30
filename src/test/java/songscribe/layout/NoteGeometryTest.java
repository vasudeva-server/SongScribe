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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.NoteElement;
import songscribe.engraving.LedgerLine;
import songscribe.engraving.StaffPosition;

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

    private static final List<Integer> LEDGERED_POSITIONS =
        List.of(LEDGERED_POSITION, StaffPosition.MIN.value(), StaffPosition.MAX.value());

    private enum NoteSize {
        FULL_SIZE,
        GRACE
    }

    private record NoteCase(NoteSize size, @Nullable Accidental accidental) {

        NoteElement at(int staffPosition) {
            return switch (size) {
                case FULL_SIZE -> note(staffPosition, accidental);
                case GRACE -> accidental == null
                    ? graceQuaver(staffPosition)
                    : graceQuaver(staffPosition, accidental);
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

    private static double extensionSs(NoteElement note) {
        return LedgerLine.LENGTH_FRACTION * note.headBBoxSs().widthSs();
    }

    private static double fullLineLeftSs(NoteElement note) {
        return note.headBBoxSs().leftSs() - extensionSs(note);
    }

    private static double expectedLineLeftSs(NoteElement note, double lineYSs) {
        var fullLeftSs = fullLineLeftSs(note);
        var box = AccidentalGeometry.drawnBoundsSs(note);

        if (box == null || lineYSs < box.topSs() || lineYSs > box.bottomSs()) {
            return fullLeftSs;
        }

        return Math.max(fullLeftSs, (box.rightSs() + note.headBBoxSs().leftSs()) / 2);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notesWithAndWithoutAnAccidental")
    void testALedgerLineReachesPastTheHeadAndStopsMidwayToAnAccidentalBesideIt(NoteCase testCase) {
        for (var staffPosition : LEDGERED_POSITIONS) {
            var note = testCase.at(staffPosition);

            var ledgerLines = NoteGeometry.ledgerLinesSs(note);

            assertThat(ledgerLines).as("the ledger lines at %d", staffPosition).isNotEmpty();
            assertThat(ledgerLines).as("the ledger lines at %d", staffPosition).allSatisfy(ledgerLine -> {
                assertThat(ledgerLine.leftSs())
                    .isCloseTo(expectedLineLeftSs(note, ledgerLine.ySs()), within(TOLERANCE_SS));
                assertThat(ledgerLine.rightSs())
                    .isCloseTo(note.headBBoxSs().rightSs() + extensionSs(note), within(TOLERANCE_SS));
            });
        }
    }

    @Test
    void testTheLedgeredNotesHoldALineThatAnAccidentalShortensAndOneThatItDoesNot() {
        var isShortened = accidentedNotes()
            .flatMap(testCase -> LEDGERED_POSITIONS.stream().map(testCase::at))
            .flatMap(note -> NoteGeometry.ledgerLinesSs(note).stream()
                .map(ledgerLine ->
                    expectedLineLeftSs(note, ledgerLine.ySs()) > fullLineLeftSs(note) + TOLERANCE_SS));

        assertThat(isShortened).contains(true, false);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notesWithAndWithoutAnAccidental")
    void testTheInkStartsAtTheHeadOrTheAccidentalWhicheverReachesFurtherLeft(NoteCase testCase) {
        var note = testCase.at(LEDGERED_POSITION);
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
