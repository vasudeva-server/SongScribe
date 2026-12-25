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
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.bareColumn;

/**
 * Which left and right notes make the stem corrections change the gap between them.
 */
class OpticalSpacingTest extends UnitTest {

    private static final int LEFT_POSITION = 0;

    /** Far enough apart in pitch that two stems in the same direction are corrected. */
    private static final int SAME_DIRECTION_INTERVAL = 2;

    /** Close enough in pitch that two stems in opposite directions overlap, whichever note is higher. */
    private static final int OPPOSITE_DIRECTION_INTERVAL = 1;

    /** The stems of the two notes of a gap, and how many staff positions the right note is below the left. */
    private record StemPair(Direction left, Direction right, int rightBelowLeft) {

        boolean isSameDirection() {
            return left == right;
        }

        NoteElement leftNote(ElementType type) {
            return noteOfType(type, LEFT_POSITION, new Stem.Forced(left), Dots.NONE);
        }

        NoteElement rightNote() {
            return note(rightPosition(), new Stem.Forced(right));
        }

        NoteElement sharpRightNote() {
            return note(rightPosition(), new Stem.Forced(right), Accidental.SHARP);
        }

        private int rightPosition() {
            return LEFT_POSITION + rightBelowLeft;
        }

        double correctionAfterSs(ElementColumn leftColumn) {
            return correctionBetweenSs(leftColumn, bareColumn(rightNote()));
        }
    }

    private record FlaggedCase(ElementType type, StemPair stems) {}

    private static Stream<StemPair> stemPairs() {
        return Stream.of(Direction.values()).flatMap(left ->
            Stream.of(Direction.values()).flatMap(right -> {
                var interval = left == right ? SAME_DIRECTION_INTERVAL : OPPOSITE_DIRECTION_INTERVAL;

                return Stream.of(new StemPair(left, right, -interval), new StemPair(left, right, interval));
            }));
    }

    private static Stream<StemPair> sameDirectionPairs() {
        return stemPairs().filter(StemPair::isSameDirection);
    }

    private static Stream<StemPair> pairsWithTheLeftStemUp() {
        return stemPairs().filter(stems -> stems.left() == Direction.UP);
    }

    private static Stream<FlaggedCase> flaggedCases() {
        return Stream.of(ElementType.values())
            .filter(ElementType::isBeamable)
            .flatMap(type -> stemPairs().map(stems -> new FlaggedCase(type, stems)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flaggedCases")
    void testAfterAnUnbeamedNoteWithAFlagTheNextStemDoesNotChangeTheGap(FlaggedCase flaggedCase) {
        var stems = flaggedCase.stems();

        assertThat(stems.correctionAfterSs(bareColumn(stems.leftNote(ElementType.CROTCHET))))
            .as("the correction after a note with no flag")
            .isNotZero();
        assertThat(stems.correctionAfterSs(bareColumn(stems.leftNote(flaggedCase.type())))).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flaggedCases")
    void testAfterABeamedNoteTheNextStemChangesTheGap(FlaggedCase flaggedCase) {
        var stems = flaggedCase.stems();
        var type = flaggedCase.type();
        var line = beamedSong(List.of(stems.leftNote(type), stems.leftNote(type))).getLine(0);
        var lastBeamedColumn = LineLayouts.columnsOf(line).columns().getLast();

        assertThat(lastBeamedColumn.beaming()).isEqualTo(Beaming.BEAMED);
        assertThat(stems.correctionAfterSs(lastBeamedColumn)).isNotZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsWithTheLeftStemUp")
    void testAfterAGraceNoteTheNextStemChangesTheGap(StemPair stems) {
        assertThat(stems.correctionAfterSs(bareColumn(graceQuaver(LEFT_POSITION)))).isNotZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sameDirectionPairs")
    void testAnAccidentalOnTheRightNoteLeavesTheSameDirectionCorrectionAsItIs(StemPair stems) {
        var leftColumn = bareColumn(stems.leftNote(ElementType.CROTCHET));
        var sharpColumn = bareColumn(stems.sharpRightNote());

        assertThat(sharpColumn.getLeftExtentSs()).as("the left edge of the accidental").isNegative();
        assertThat(correctionBetweenSs(leftColumn, sharpColumn))
            .isNotZero()
            .isCloseTo(stems.correctionAfterSs(leftColumn), within(TOLERANCE_SS));
    }

    private static double correctionBetweenSs(ElementColumn left, ElementColumn right) {
        return OpticalSpacing.correctionSs(ColumnGap.isolated(left, right));
    }
}
