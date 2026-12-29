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

import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.lineNotLastInItsSong;
import static songscribe.dom.SongFactory.noteLine;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.dottedCrotchet;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverWithFall;
import static songscribe.NullGuards.assertNonNull;

class LayoutHitTesterTest extends UnitTest {

    private static final int NOTE_POSITION = 3;

    /** Farther than the distance between two neighboring notes on a line with room to spare. */
    private static final double PAST_THE_NEXT_NOTE_SS = 10.0;

    /** Moves a grace note so near its main note that the two overlap, which spacing alone never does. */
    private static final double ONTO_THE_MAIN_NOTE_SS = 2.6;

    /** Less than the room between two neighbors. */
    private static final double BESIDE_SS = 0.01;

    @Test
    void testAnElementIsFoundWhenTheElementBeforeItIsMovedPastIt() {
        var moved = StaffElementFactory.movedSideways(crotchet(), PAST_THE_NEXT_NOTE_SS);
        var next = crotchet();
        var line = lineNotLastInItsSong(draft -> {
            draft.append(moved);
            draft.append(next);
        });
        var layout = LineLayouts.layOut(line);
        var nextColumn = layout.requireElementColumn(next);

        assertThat(layout.getElementXSs(moved))
            .as("the whole of the next note, and so the mouse, is left of the moved note")
            .isGreaterThan(nextColumn.getRightEdgeXSs());

        assertThat(new LayoutHitTester(layout).previewSlotAt(nextColumn.getNoteheadCenterXSs()))
            .isEqualTo(new PreviewSlot.OnElement(line.getElementIndex(next)));
    }

    @Test
    void testAGraceNoteIsFoundWhereItOverlapsItsMainNote() {
        var graceNote = StaffElementFactory.movedSideways(graceQuaver(), ONTO_THE_MAIN_NOTE_SS);
        var mainNote = crotchet();
        var line = lineNotLastInItsSong(draft -> {
            draft.append(graceNote);
            draft.append(mainNote);
        });
        var layout = LineLayouts.layOut(line);
        var graceColumn = layout.requireElementColumn(graceNote);
        var mainColumn = layout.requireElementColumn(mainNote);
        var overlapLeftXSs = Math.max(graceColumn.getXSs(), mainColumn.getXSs());
        var overlapRightXSs = Math.min(graceColumn.getRightEdgeXSs(), mainColumn.getRightEdgeXSs());

        assertThat(overlapLeftXSs).as("the areas overlap").isLessThan(overlapRightXSs);

        assertThat(new LayoutHitTester(layout).previewSlotAt((overlapLeftXSs + overlapRightXSs) / 2))
            .isEqualTo(new PreviewSlot.OnElement(line.getElementIndex(graceNote)));
    }

    @Test
    void testAnAccidentalIsNoPartOfTheAreaOfItsNote() {
        var sharpNote = note(NOTE_POSITION, Accidental.SHARP);
        var layout = LineLayouts.layOut(lineNotLastInItsSong(draft -> draft.append(sharpNote)));
        var column = layout.requireElementColumn(sharpNote);
        var leftEdgeXSs = column.getLeftEdgeXSs();
        var originXSs = column.getXSs();

        assertThat(leftEdgeXSs).as("the accidental stands in front of the note").isLessThan(originXSs);

        assertThat(new LayoutHitTester(layout).previewSlotAt((leftEdgeXSs + originXSs) / 2))
            .isEqualTo(new PreviewSlot.Beside(0));
    }

    /** Where the pointer is on a line, the slot there, and the index of an insertion there. */
    private record PointerCase(
        String description, Supplier<Line> line, ToDoubleFunction<LineColumns> mouseXSs,
        PreviewSlot slot, int insertionIndex) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PointerCase> pointerCases() {
        Supplier<Line> twoNotes = () -> lineNotLastInItsSong(draft -> {
            draft.append(crotchet());
            draft.append(crotchet());
        });
        Supplier<Line> barBeforeACautionary = () -> buildSong(
            draft -> {
                draft.append(crotchet());
                draft.append(elementOf(ElementType.DOUBLE_BARLINE));
            },
            draft -> draft.line().setKey(Key.TWO_SHARPS)).getLine(0);
        Supplier<Line> terminal = () -> buildSong(draft -> {
            draft.append(crotchet());
            draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE));
        }).getLine(0);

        var dottedNote = dottedCrotchet();
        var flaggedNote = quaver(NOTE_POSITION, new Stem.Forced(Direction.UP));
        var noteWithFall = quaverWithFall(NOTE_POSITION, new Stem.Forced(Direction.DOWN));

        return Stream.of(
            overAMark("over the dot of a note", dottedNote,
                noteXSs -> noteXSs + DotGeometry.dotsRightExtentSs(dottedNote, Beaming.UNBEAMED)),
            overAMark("over the flag of a note", flaggedNote,
                noteXSs -> noteXSs
                    + assertNonNull(StemGeometry.flagBBoxLocalSs(flaggedNote, Beaming.UNBEAMED)).rightSs()),
            overAMark("over the fall of a note", noteWithFall,
                noteXSs -> SlideLayout.Fall
                    .after(SlideLayout.NoteAnchors.of(noteWithFall, noteXSs, Beaming.UNBEAMED))
                    .inkRectSs()
                    .getMaxX()),
            new PointerCase("left of the first element", twoNotes,
                columns -> column(columns, 0).getXSs() - BESIDE_SS, new PreviewSlot.Beside(0), 0),
            new PointerCase("over an element", twoNotes,
                columns -> column(columns, 1).getNoteheadCenterXSs(), new PreviewSlot.OnElement(1), 1),
            new PointerCase("between two elements", twoNotes,
                columns -> column(columns, 0).getRightEdgeXSs() + BESIDE_SS, new PreviewSlot.Beside(1), 1),
            new PointerCase("right of the last element", twoNotes,
                columns -> column(columns, 1).getRightEdgeXSs() + BESIDE_SS, new PreviewSlot.Beside(2), 2),
            new PointerCase("right of the music in front of a bar before a cautionary", barBeforeACautionary,
                columns -> column(columns, 0).getRightEdgeXSs() + BESIDE_SS, new PreviewSlot.Beside(1), 1),
            new PointerCase("over a bar before a cautionary", barBeforeACautionary,
                columns -> column(columns, 1).getRightEdgeXSs() - BESIDE_SS, new PreviewSlot.OnElement(1), 1),
            new PointerCase("right of the song's terminal", terminal,
                columns -> column(columns, 1).getRightEdgeXSs() + BESIDE_SS, new PreviewSlot.Beside(1), 1),
            new PointerCase("on a line with no elements",
                () -> lineNotLastInItsSong(draft -> {}),
                columns -> 0, new PreviewSlot.Beside(0), 0));
    }

    /**
     * The pointer just inside the right edge of a mark of {@code note}, alone on its line.
     *
     * @param markRightXSs the right edge of the mark, from the X of the note's column
     */
    private static PointerCase overAMark(String description, NoteElement note, DoubleUnaryOperator markRightXSs) {
        return new PointerCase(description,
            () -> lineNotLastInItsSong(draft -> draft.append(note)),
            columns -> markRightXSs.applyAsDouble(column(columns, 0).getXSs()) - BESIDE_SS,
            new PreviewSlot.OnElement(0), 0);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pointerCases")
    void testThePointerHasTheSlotAndTheInsertionIndexOfItsPlace(PointerCase pointerCase) {
        var layout = LineLayouts.layOut(pointerCase.line().get());
        var tester = new LayoutHitTester(layout);
        var mouseXSs = pointerCase.mouseXSs().applyAsDouble(layout.lineColumns());

        assertThat(tester.previewSlotAt(mouseXSs)).isEqualTo(pointerCase.slot());
        assertThat(tester.findInsertionIndex(mouseXSs)).isEqualTo(pointerCase.insertionIndex());
    }

    /** @param target {@code null} when no key can be edited at {@code mouseXSs} */
    private record KeyEditCase(
        String description, LayoutResult layout, double mouseXSs, @Nullable KeyEditTarget target) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<KeyEditCase> keyEditCases() {
        var song = buildSong(
            noteLine(Key.NO_ACCIDENTALS),
            draft -> notesAroundKeyChange(draft, Key.FIVE_FLATS),
            noteLine(Key.TWO_SHARPS));
        var line = song.getLine(1);
        var layout = LineLayouts.layOut(line);
        var keyChange = keyChangeAt(line, MID_LINE_KEY_CHANGE_INDEX);
        var keyChangeColumn = layout.requireElementColumn(keyChange);
        var cautionary = (CautionaryKeySignature.Placement.WithBarLine) assertNonNull(
            layout.cautionaryPlacement());

        return Stream.of(
            new KeyEditCase("in the header of a line with no key of its own", layout,
                layout.staffHeader().clefXSs(), new KeyEditTarget.LineKey(line)),
            new KeyEditCase("on a key change inside the line", layout,
                (keyChangeColumn.getXSs() + keyChangeColumn.getRightEdgeXSs()) / 2,
                new KeyEditTarget.MidLine(keyChange)),
            new KeyEditCase("on the accidentals of the cautionary", layout,
                cautionary.accidentalsXSs() + cautionary.run().widthSs() / 2,
                new KeyEditTarget.LineKey(song.getLine(2))),
            new KeyEditCase("on the barline that the cautionary draws", layout,
                cautionary.barLineXSs() + BESIDE_SS, null),
            new KeyEditCase("on a note", layout,
                column(layout.lineColumns(), 0).getNoteheadCenterXSs(), null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyEditCases")
    void testThePointerEditsTheKeyOfItsPlaceAndNoneOffEveryKey(KeyEditCase keyEditCase) {
        assertThat(new LayoutHitTester(keyEditCase.layout()).hitTestKeyEdit(keyEditCase.mouseXSs()))
            .isEqualTo(keyEditCase.target());
    }

    private static ElementColumn column(LineColumns columns, int index) {
        return columns.columns().get(index);
    }
}
