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

import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

class LayoutResultTest extends UnitTest {

    /** A note, and how far from its origin the far edge of a mark it carries lies. */
    private record MarkedNoteCase(
        String description, Supplier<NoteElement> note, ToDoubleFunction<NoteElement> markFarEdgeXSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MarkedNoteCase> markedNoteCases() {
        return Stream.of(
            new MarkedNoteCase(
                "a note with a sharp",
                () -> note(0, Accidental.SHARP),
                NoteGeometry::inkLeftSs),
            new MarkedNoteCase(
                "an unbeamed quaver with its stem up",
                () -> quaver(0, new Stem.Forced(Direction.UP)),
                note -> {
                    var flagBoxSs = StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED);

                    assertThat(flagBoxSs).as("the note has a flag").isNotNull();

                    return flagBoxSs.rightSs();
                }),
            new MarkedNoteCase(
                "a dotted note with no flag",
                () -> noteOfType(ElementType.CROTCHET, 0, Stem.AUTO, Dots.ONE),
                note -> DotGeometry.dotsRightExtentSs(note, Beaming.UNBEAMED)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markedNoteCases")
    void testTheRectangleOfANoteCoversItsNoteheadAndNotItsMark(MarkedNoteCase noteCase) {
        var note = noteCase.note().get();
        var layout = LineLayouts.layOut(buildSong(draft -> draft.append(note)).getLine(0));
        var rect = layout.elementHitRectSs(note);
        var noteheadLeftXSs = layout.getElementXSs(note);
        var noteheadHalfWidthSs = note.getGlyphWidthSs() / 2;
        var noteheadCenterXSs = noteheadLeftXSs + noteheadHalfWidthSs;
        var markFarEdgeXSs = noteheadLeftXSs + noteCase.markFarEdgeXSs().applyAsDouble(note);
        // The rectangle and the notehead share a center, so one distance from it places the mark against both.
        var markReachSs = Math.abs(markFarEdgeXSs - noteheadCenterXSs);

        assertThat(markReachSs).as("the mark reaches past the notehead").isGreaterThan(noteheadHalfWidthSs);
        assertThat(rect.getCenterX()).isCloseTo(noteheadCenterXSs, within(LineLayouts.TOLERANCE_SS));
        assertThat(markReachSs).as("the mark reaches past the rectangle").isGreaterThan(rect.getWidth() / 2);
    }

    @Test
    void testTheRectangleOfAKeyChangeCoversItsWholeSignature() {
        var line = buildSong(draft -> notesAroundKeyChange(draft, Key.SEVEN_FLATS)).getLine(0);
        var keyChange = line.getElement(MID_LINE_KEY_CHANGE_INDEX);
        var layout = LineLayouts.layOut(line);
        var rect = layout.elementHitRectSs(keyChange);

        assertThat(rect.getMinX()).isLessThanOrEqualTo(layout.getElementXSs(keyChange));
        assertThat(rect.getMaxX())
            .isGreaterThanOrEqualTo(layout.getElementXSs(keyChange) + keyChange.getGlyphWidthSs());
    }

    @Test
    void testTheRectangleOfABarlineReachesEquallyFarPastBothOfItsSides() {
        var barline = singleBarline();
        var layout = LineLayouts.layOut(buildSong(draft -> draft.append(barline)).getLine(0));
        var rect = layout.elementHitRectSs(barline);

        assertThat(rect.getWidth()).isGreaterThan(barline.getGlyphWidthSs());
        assertThat(rect.getCenterX())
            .isCloseTo(layout.getElementXSs(barline) + barline.getGlyphWidthSs() / 2, within(LineLayouts.TOLERANCE_SS));
    }
}
