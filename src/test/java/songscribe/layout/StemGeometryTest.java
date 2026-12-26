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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;
import songscribe.engraving.StaffPosition;
import songscribe.engraving.StemMetrics;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The length of a note's stem at every staff position and stem, and where the flag box puts its tip
 * against the stem that {@link LayoutEngine} stores for it.
 */
class StemGeometryTest extends UnitTest {

    /** Far enough from the middle line that a stem toward it is lengthened to reach it. */
    private static final int FAR_FROM_MIDDLE_POSITION = 10;

    private static final int GRACE_POSITION = 2;

    private static final int HOST_POSITION = 0;

    /**
     * @param notes the line, in order, its first note the one checked. A supplier, because each test
     *              lays out its own notes
     */
    private record StemCase(String description, Supplier<List<NoteElement>> notes) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<StemCase> flaggedCases() {
        var fullSizeCases = fullSizeTypes()
            .filter(StemGeometryTest::isFlagged)
            .flatMap(type -> Arrays.stream(Direction.values()).map(direction -> new StemCase(
                "%s, stem forced %s".formatted(type, direction),
                () -> List.of(
                    noteOfType(type, FAR_FROM_MIDDLE_POSITION, new Stem.Forced(direction), Dots.NONE)))));
        var graceCases = graceTypes()
            .filter(StemGeometryTest::isFlagged)
            .map(type -> new StemCase(
                type.toString(),
                () -> List.of(
                    noteOfType(type, GRACE_POSITION, Stem.AUTO, Dots.NONE),
                    quaver(HOST_POSITION, Stem.AUTO))));

        return Stream.concat(fullSizeCases, graceCases);
    }

    private static boolean isFlagged(ElementType type) {
        return type.getFlagGlyph(Direction.UP) != null;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flaggedCases")
    void testFlagBoxAttachesAtTheStoredStemTip(StemCase testCase) {
        var notes = testCase.notes().get();
        var line = songOfLines(List.of(notes)).getLine(0);
        var note = notes.getFirst();
        var direction = note.direction();
        var noteType = note.getType();

        var stemLayout = LineLayouts.layOut(line).requireStemLayout(note);
        var storedTipLocalSs = stemLayout.tipYSs() - note.getStaffPosition().toSs();

        var flagGlyph = noteType.getFlagGlyph(direction);
        assertThat(flagGlyph).as("the note has a flag").isNotNull();
        var glyphTopFromOriginSs = SMuFLMetadata.bboxSs(flagGlyph).topSs() * noteType.partScales().flag();

        var flagBox = StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED);

        assertThat(flagBox).isNotNull();
        assertThat(flagBox.topSs() - glyphTopFromOriginSs).isCloseTo(storedTipLocalSs, within(TOLERANCE_SS));
    }

    private static Stream<ElementType> stemmedTypes() {
        return Arrays.stream(ElementType.values()).filter(ElementType::isNoteWithStem);
    }

    private static Stream<ElementType> graceTypes() {
        return stemmedTypes().filter(ElementType::isGraceNote);
    }

    private static Stream<ElementType> fullSizeTypes() {
        return stemmedTypes().filter(type -> !type.isGraceNote());
    }

    @ParameterizedTest
    @MethodSource("stemmedTypes")
    void testAStandardStemTipIsTheStandardLengthOfTheTypeFromTheNote(ElementType type) {
        for (var note : notesAtEveryPosition(type, candidate -> true)) {
            assertThat(alongStemSs(note, StemGeometry.standardStemTipYSs(note))).as(describe(note))
                .isCloseTo(standardLengthSs(type), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest
    @MethodSource("graceTypes")
    void testAnUnbeamedGraceStemHasItsStandardLength(ElementType type) {
        for (var note : notesAtEveryPosition(type, candidate -> true)) {
            assertThat(unbeamedLengthSs(note)).as(describe(note))
                .isCloseTo(standardLengthSs(type), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest
    @MethodSource("fullSizeTypes")
    void testAnUnbeamedStemTowardTheMiddleLineReachesAtLeastThatLine(ElementType type) {
        for (var note : notesAtEveryPosition(type, candidate -> distanceToMiddleSs(candidate) > 0)) {
            assertThat(unbeamedLengthSs(note)).as(describe(note))
                .isGreaterThanOrEqualTo(distanceToMiddleSs(note));
        }
    }

    @ParameterizedTest
    @MethodSource("fullSizeTypes")
    void testAnUnbeamedStemAgainstItsNaturalDirectionIsShortenedUpToTheLimit(ElementType type) {
        for (var note : notesAtEveryPosition(type, NoteElement::stemOpposesNaturalDirection)) {
            var shortenedSs = Math.min(
                StemGeometry.MAX_FORCED_SHORTEN_SS,
                StemGeometry.FORCED_SHORTEN_PER_STEP_SS * (Math.abs(note.getStaffPosition().value()) + 1));

            assertThat(unbeamedLengthSs(note)).as(describe(note))
                .isCloseTo(standardLengthSs(type) - shortenedSs, within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest
    @MethodSource("fullSizeTypes")
    void testAnyOtherUnbeamedStemHasItsStandardLength(ElementType type) {
        Predicate<NoteElement> neitherShortenedNorLengthened =
            note -> !note.stemOpposesNaturalDirection() && distanceToMiddleSs(note) <= standardLengthSs(type);

        for (var note : notesAtEveryPosition(type, neitherShortenedNorLengthened)) {
            assertThat(unbeamedLengthSs(note)).as(describe(note))
                .isCloseTo(standardLengthSs(type), within(TOLERANCE_SS));
        }
    }

    /**
     * @return the notes of {@code type} that match {@code promised}, out of every staff position with
     *     every stem; never empty, so that a promise cannot pass unchecked
     */
    private static List<NoteElement> notesAtEveryPosition(ElementType type, Predicate<? super NoteElement> promised) {
        var stems = List.of(Stem.AUTO, new Stem.Forced(Direction.UP), new Stem.Forced(Direction.DOWN));
        var notes = new ArrayList<NoteElement>();

        for (var position = StaffPosition.MIN.value(); position <= StaffPosition.MAX.value(); position++) {
            for (var stem : stems) {
                var note = noteOfType(type, position, stem, Dots.NONE);

                if (promised.test(note)) {
                    notes.add(note);
                }
            }
        }

        assertThat(notes).as("notes of %s to check", type).isNotEmpty();

        return notes;
    }

    private static String describe(NoteElement note) {
        return "%s at %d, stem %s".formatted(note.getType(), note.getStaffPosition().value(), note.direction());
    }

    private static double standardLengthSs(ElementType type) {
        return StemMetrics.STEM_LENGTH_SS * type.partScales().stemLength();
    }

    /** @return {@code ySs} measured from the note's origin in the direction its stem points */
    private static double alongStemSs(NoteElement note, double ySs) {
        return note.direction().isUp() ? -ySs : ySs;
    }

    private static double unbeamedLengthSs(NoteElement note) {
        return alongStemSs(note, StemGeometry.unbeamedStemTipYSs(note));
    }

    /** @return positive when the stem points toward the middle line */
    private static double distanceToMiddleSs(NoteElement note) {
        return alongStemSs(note, -note.getStaffPosition().toSs());
    }
}
