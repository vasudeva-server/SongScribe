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

package songscribe.layout.stacking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tuplet;
import songscribe.layout.AccidentalGeometry;
import songscribe.layout.LineLayouts;
import songscribe.layout.TupletGeometry;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.note;

class VerticalStackingCalculatorTest extends UnitTest {

    /** So far above the staff that the sign of the note is the highest ink of its line. */
    private static final int HIGH_POSITION = -10;

    private static final int TRIPLET_NOTE_COUNT = 3;

    @Test
    void testTheHeightAboveTheStaffReachesTheAccidentalOfAHighNote() {
        var note = note(HIGH_POSITION, Accidental.SHARP);
        // The second line, because the tempo mark and the credits of the first stand above the note.
        var song = buildSong(line -> line.append(crotchet()), line -> line.append(note));

        var result = LineLayouts.layOut(song.getLine(1));

        var bounds = AccidentalGeometry.stackingBoundsSs(note);
        assertThat(bounds).isNotNull();
        assertThat(result.aboveMidlineSs())
            .isGreaterThanOrEqualTo(-(bounds.topSs() + note.getStaffPosition().toSs()));
    }

    @ParameterizedTest
    @EnumSource(ArticulationType.class)
    void testATupletBracketStandsClearOfTheArticulationOfItsNote(ArticulationType type) {
        var bare = tripletOfHighNotes();
        var articulated = tripletOfHighNotes();
        var articulation = new Articulation(type);
        var note = (NoteElement) articulated.line().getElement(1);
        articulated.line().getSong().withModification(
            () -> articulated.line().write(note, new ElementWrite.PutArticulation(articulation)));

        var bareBracket = bracketOf(bare);
        var layout = LineLayouts.layOut(articulated.line());
        var bracket = layout.decorationLayouts().tuplets().get(articulated.tuplet());
        assertThat(bracket).isNotNull();
        var markRectSs = layout.decorationLayouts().requireDecorationLayout(articulation).inkRectSs();

        var bracketTopSs = bracket.boxTopYAtSs(markRectSs.getCenterX());
        assertThat(bracketTopSs)
            .as("the bracket moves out for the articulation")
            .isLessThan(bareBracket.boxTopYAtSs(markRectSs.getCenterX()));
        assertThat(bracketTopSs + bracket.heightSs())
            .as("the bottom of the bracket stands above the articulation")
            .isLessThan(markRectSs.getMinY());
    }

    @Test
    void testATrillStandsOutsideATupletBracket() {
        var triplet = tripletOfHighNotes();
        var line = triplet.line();
        var trill = addInEdit(line.getSong(), () -> trillOver(line, new ElementRange(1, 1)));

        var layout = LineLayouts.layOut(line);
        var bracket = layout.decorationLayouts().tuplets().get(triplet.tuplet());
        assertThat(bracket).isNotNull();
        var trillRectSs = layout.decorationLayouts().requireDecorationLayout(trill).inkRectSs();

        assertThat(trillRectSs.getMaxY())
            .as("the trill stands above the bracket at both of its edges")
            .isLessThan(bracket.boxTopYAtSs(trillRectSs.getMinX()))
            .isLessThan(bracket.boxTopYAtSs(trillRectSs.getMaxX()));
    }

    private record Triplet(Line line, Tuplet tuplet) {}

    private static Triplet tripletOfHighNotes() {
        var line = buildSong(
            draft -> draft.append(crotchet()),
            draft -> {
                for (var i = 0; i < TRIPLET_NOTE_COUNT; i++) {
                    draft.append(note(HIGH_POSITION, (Accidental) null));
                }
            }).getLine(1);
        var tuplet = addInEdit(
            line.getSong(),
            () -> tripletOver(line, new ElementRange(0, TRIPLET_NOTE_COUNT - 1), NoteValue.QUARTER));

        return new Triplet(line, tuplet);
    }

    private static TupletGeometry.PlacedMark bracketOf(Triplet triplet) {
        var bracket = LineLayouts.layOut(triplet.line()).decorationLayouts().tuplets().get(triplet.tuplet());
        assertThat(bracket).isNotNull();

        return bracket;
    }
}
