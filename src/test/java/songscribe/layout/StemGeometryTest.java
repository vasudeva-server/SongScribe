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
import songscribe.engraving.GraceNoteMetrics;
import songscribe.engraving.StaffPosition;
import songscribe.engraving.StemMetrics;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * The length of a note's stem, and where the flag box and the column's stem-side edge put its tip,
 * against the stem that {@link LayoutEngine} stores for it.
 */
class StemGeometryTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    /** The middle line: an auto stem here is neither lengthened nor forced. */
    private static final int MIDDLE_LINE_POSITION = 0;

    /** Far enough from the middle line that an auto stem is lengthened to reach it. */
    private static final int FAR_FROM_MIDDLE_POSITION = 10;

    /** Off the middle line, so a stem forced away from its natural direction is shortened. */
    private static final int OFF_MIDDLE_POSITION = 4;

    private static final int GRACE_POSITION = 2;

    /**
     * @param notes the line, in order; unbeamed, its first note the one checked, and beamed, the
     *              group the beam spans. A supplier, because each test lays out its own notes
     */
    private record StemCase(String description, Supplier<List<NoteElement>> notes) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<StemCase> unbeamedCases() {
        return Stream.of(
            new StemCase("standard length", () -> List.of(quaver(MIDDLE_LINE_POSITION, Stem.AUTO))),
            new StemCase("lengthened toward the middle line",
                () -> List.of(quaver(FAR_FROM_MIDDLE_POSITION, Stem.AUTO))),
            new StemCase("lengthened toward the middle line, stem down",
                () -> List.of(quaver(-FAR_FROM_MIDDLE_POSITION, Stem.AUTO))),
            new StemCase("forced short", () -> List.of(forcedAgainstNature(OFF_MIDDLE_POSITION))),
            new StemCase("grace note",
                () -> List.of(graceQuaver(GRACE_POSITION), quaver(MIDDLE_LINE_POSITION, Stem.AUTO))));
    }

    private static Stream<StemCase> beamedCases() {
        return Stream.of(
            new StemCase("stems up",
                () -> List.of(quaver(FAR_FROM_MIDDLE_POSITION, Stem.AUTO), quaver(OFF_MIDDLE_POSITION, Stem.AUTO))),
            new StemCase("stems down",
                () -> List.of(quaver(-FAR_FROM_MIDDLE_POSITION, Stem.AUTO), quaver(-OFF_MIDDLE_POSITION, Stem.AUTO))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unbeamedCases")
    void testFlagBoxAttachesAtTheStoredStemTip(StemCase testCase) {
        var notes = testCase.notes().get();
        var line = songOfLines(List.of(notes)).getLine(0);
        var note = notes.getFirst();
        var direction = note.direction();
        var noteType = note.getType();

        var stemLayout = LineLayouts.layOut(line).getStemLayout(note);
        assertThat(stemLayout).as("the stem is laid out").isNotNull();
        var storedTipLocalSs = stemLayout.tipYSs(direction) - note.getStaffPosition().toSs();

        var flagGlyph = noteType.getFlagGlyph(direction);
        assertThat(flagGlyph).as("the note has a flag").isNotNull();
        var scale = noteType.isGraceNote() ? (double) GraceNoteMetrics.FLAG_SCALE : 1.0;
        var glyphTopFromOriginSs = SMuFLMetadata.bboxSs(flagGlyph).topSs() * scale;

        var flagBox = StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED);

        assertThat(flagBox).isNotNull();
        assertThat(flagBox.topSs() - glyphTopFromOriginSs).isCloseTo(storedTipLocalSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unbeamedCases")
    void testAnUnbeamedColumnsStemSideEdgeIsTheStoredStemTip(StemCase testCase) {
        var notes = testCase.notes().get();
        var line = songOfLines(List.of(notes)).getLine(0);
        var note = notes.getFirst();
        var direction = note.direction();

        var stemLayout = LineLayouts.layOut(line).getStemLayout(note);
        assertThat(stemLayout).as("the stem is laid out").isNotNull();
        var column = new ElementColumnBuilder(LineLayouts.LYRIC_MEASUREMENT).buildColumns(line).getFirst();

        assertThat(stemSideEdgeYSs(column, note)).isCloseTo(stemLayout.tipYSs(direction), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beamedCases")
    void testABeamedColumnsStemSideEdgeIsAStemOfStandardLength(StemCase testCase) {
        var notes = testCase.notes().get();
        var line = beamedSong(notes).getLine(0);
        var columns = new ElementColumnBuilder(LineLayouts.LYRIC_MEASUREMENT).buildColumns(line);

        for (var i = 0; i < notes.size(); i++) {
            var note = notes.get(i);
            var standardLenSs = StemMetrics.STEM_LENGTH_SS;
            var headYSs = note.getStaffPosition().toSs();
            var expectedTipYSs = note.direction().isUp() ? headYSs - standardLenSs : headYSs + standardLenSs;

            assertThat(stemSideEdgeYSs(columns.get(i), note)).as("note %d", i)
                .isCloseTo(expectedTipYSs, within(TOLERANCE_SS));
        }
    }

    private static Stream<ElementType> stemmedTypes() {
        return Arrays.stream(ElementType.values()).filter(ElementType::isNoteWithStem);
    }

    @ParameterizedTest
    @MethodSource("stemmedTypes")
    void testStemTipsKeepTheirLengthRulesAtEveryPositionAndStem(ElementType type) {
        var standardLenSs = type.isGraceNote()
            ? StemMetrics.GRACE_NOTE_STEM_LENGTH_SS
            : StemMetrics.STEM_LENGTH_SS;
        var stems = List.of(Stem.AUTO, new Stem.Forced(Direction.UP), new Stem.Forced(Direction.DOWN));

        for (var position = StaffPosition.MIN.value(); position <= StaffPosition.MAX.value(); position++) {
            for (var stem : stems) {
                var note = noteOfType(type, position, stem, Dots.NONE);
                var sign = note.direction().isUp() ? -1 : 1;
                var description = "%s at %d, %s".formatted(type, position, stem);

                assertThat(sign * StemGeometry.stemTipYSs(note, Beaming.BEAMED)).as(description)
                    .isCloseTo(standardLenSs, within(TOLERANCE_SS));

                var lengthSs = sign * StemGeometry.stemTipYSs(note, Beaming.UNBEAMED);
                // Positive when the stem points toward the middle line.
                var distanceToMiddleSs = -sign * note.getStaffPosition().toSs();

                if (type.isGraceNote()) {
                    assertThat(lengthSs).as(description).isCloseTo(standardLenSs, within(TOLERANCE_SS));
                } else if (note.stemOpposesNaturalDirection()) {
                    var shortenedSs = Math.min(
                        StemGeometry.MAX_FORCED_SHORTEN_SS,
                        StemGeometry.FORCED_SHORTEN_PER_STEP_SS * (Math.abs(position) + 1));
                    assertThat(lengthSs).as(description)
                        .isCloseTo(standardLenSs - shortenedSs, within(TOLERANCE_SS));
                } else if (distanceToMiddleSs > standardLenSs) {
                    assertThat(lengthSs).as(description).isGreaterThanOrEqualTo(distanceToMiddleSs);
                } else {
                    assertThat(lengthSs).as(description).isCloseTo(standardLenSs, within(TOLERANCE_SS));
                }
            }
        }
    }

    private static double stemSideEdgeYSs(ElementColumn column, NoteElement note) {
        return note.direction().isUp() ? column.getAbsoluteTopYSs() : column.getAbsoluteBottomYSs();
    }

    private static NoteElement forcedAgainstNature(int staffPosition) {
        var natural = quaver(staffPosition, Stem.AUTO).direction();
        return quaver(staffPosition, new Stem.Forced(natural.opposite()));
    }
}
