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

package songscribe.e2e;

import java.awt.Point;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ToggleNotationAction;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * The keys that act on the note placed last in edit mode: they join it with the note before it, or
 * give it a slide, and they still act on it after the edit that placed it removed a note in front of
 * it.
 */
class LastInsertionTest extends E2ETest {

    private static final StaffPosition ABOVE_THE_MIDDLE_LINE = new StaffPosition(2);

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testTheKeysAfterAPlacementActOnThePlacedNoteAndTheNoteBeforeIt() {
        var fixture = SongFixture.TWO_EIGHTH_NOTES;
        score.loadFixture(fixture);
        var before = fixture.at(Place.SECOND_NOTE);
        var beamed = after(before);
        var tied = after(beamed);
        var higher = after(tied);
        score.enterEditMode();
        score.selectDuration(Actions.EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));

        app.pressKey(ToggleNotationAction.BEAM_KEYSTROKE);
        assertThat(isOneBeamOver(before, beamed)).as("B beams the placed note with the one before").isTrue();

        // A beam cannot hold tied notes, so the tie needs a note that the beam does not hold.
        app.clickAt(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));

        app.pressKey(ToggleNotationAction.TIE_KEYSTROKE);
        assertThat(isTiedToNext(beamed)).as("T ties the note before to the placed note").isTrue();

        app.clickAt(score.insertionPoint(FIRST_LINE, ABOVE_THE_MIDDLE_LINE));

        app.pressKey(ToggleNotationAction.GLISSANDO_KEYSTROKE);
        assertThat(slideOf(tied)).as("the glissando key puts it on the note before").isEqualTo(Slide.GLISSANDO);

        app.pressKey(ToggleNotationAction.FALL_KEYSTROKE);
        assertThat(slideOf(higher)).as("F puts a fall on the placed note").isEqualTo(Slide.FALL);

        undo.undo();
        assertThat(slideOf(higher)).as("one Undo removes the fall").isNull();
        assertThat(slideOf(tied)).as("the glissando is its own step").isEqualTo(Slide.GLISSANDO);
    }

    @Test
    void testAKeyAfterAPlacementThatRemovedAGraceNoteActsOnThePlacedNote() {
        var fixture = SongFixture.GRACE_PAIR;
        score.loadFixture(fixture);
        var host = fixture.at(Place.HOST_NOTE);
        score.enterEditMode();
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        // The grace note is on the middle line, so a note put there in place of its host takes it.
        var overTheHost = new Point(
            score.elementScreenPoint(host).x,
            score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE).y);

        app.clickAt(overTheHost);
        assertThat(score.elementTypes(FIRST_LINE)).as("the grace note is removed")
            .containsExactly(ElementType.CROTCHET);

        app.pressKey(ToggleNotationAction.FALL_KEYSTROKE);

        assertThat(slideOf(fixture.at(Place.GRACE_NOTE))).as("F puts a fall on the placed note")
            .isEqualTo(Slide.FALL);
    }

    private static ElementLocation after(ElementLocation location) {
        return new ElementLocation(location.lineIndex(), location.elementIndex() + 1);
    }

    private boolean isOneBeamOver(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var spans = score.song().getLine(first.lineIndex()).spanRegistry();
            var beam = spans.findBeamAt(first.elementIndex());

            //noinspection ObjectEquality
            return beam != null && beam == spans.findBeamAt(last.elementIndex());
        });
    }

    private boolean isTiedToNext(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> score.song().elementAt(location) instanceof NoteElement note && note.isTiedToNext());
    }

    private @Nullable Slide slideOf(ElementLocation location) {
        return GuiActionRunner.execute(
            () -> ((NoteElement) score.song().elementAt(location)).getSlide());
    }
}
