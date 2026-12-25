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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * When the first click of a double-click or a triple-click enters a note, a grace note or a paste,
 * the later clicks do nothing. The click that brings the application back from another one does
 * nothing else either, and the next click acts as usual. A Shift pressed after the mouse button does
 * not turn a click into a Shift-click.
 */
class ClickGestureTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private static final KeyStroke ESCAPE = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testATripleClickEntersOneNoteAsOneUndoStep() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        app.tripleClickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementCount(FIRST_LINE)).as("the three clicks enter one note").isEqualTo(notesBefore + 1);
        undo.undo();
        undo.assertUnmodified(cleanTitle, "one Undo takes the three clicks back");
        assertThat(score.elementCount(FIRST_LINE)).as("Undo removes the note").isEqualTo(notesBefore);
    }

    @Test
    void testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);

        try {
            app.doubleClickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

            assertThat(dialogs.showingAlerts()).as("no alert shows").isEmpty();
            assertThat(score.elementCount(FIRST_LINE)).as("the two clicks enter one element").isEqualTo(notesBefore + 1);
            assertThat(score.elementsOf(FIRST_LINE).get(notesBefore).getType())
                .as("the element is the grace note")
                .isEqualTo(ElementType.GRACE_QUAVER);
            score.awaitHostCanBePlaced();
        } finally {
            app.pressKey(ESCAPE);
        }
    }

    @Test
    void testADoubleClickThatPlacesAPasteOnlyPastes() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var notesBefore = score.elementCount(FIRST_LINE);
        score.copyWithShortcut(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        score.enterEditMode();

        try {
            score.startPaste();

            app.doubleClickAt(score.insertionPointBefore(
                SongFixture.THREE_NOTES.at(Place.BARE_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            assertThat(score.elementCount(FIRST_LINE)).as("the two clicks paste one note").isEqualTo(notesBefore + 1);
            assertThat(score.isPlacementPending()).as("paste mode is over").isFalse();
            undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var notesBefore = score.elementCount(FIRST_LINE);
        var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);

        app.returnFromOtherApplicationWithClickAt(point);
        assertThat(score.elementCount(FIRST_LINE)).as("the click that brings the application back enters no note")
            .isEqualTo(notesBefore);

        app.clickAt(point);
        assertThat(score.elementCount(FIRST_LINE)).as("the next click at the same point enters a note")
            .isEqualTo(notesBefore + 1);
    }

    @Test
    void testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        var secondNote = fixture.at(Place.SECOND_NOTE);
        var thirdNote = fixture.at(Place.THIRD_NOTE);
        score.selectRange(firstNote, secondNote);
        assertSelected("the Shift-click extends the selection",
            new ElementRange(firstNote.elementIndex(), secondNote.elementIndex()));

        app.clickWithShiftAfterPressAt(score.elementScreenPoint(thirdNote));

        assertSelected("only the third note is selected", ElementRange.single(thirdNote.elementIndex()));
    }

    private void assertSelected(String description, ElementRange expected) {
        var selection = score.selection();
        assertThat(selection).as(description).isNotNull();
        assertThat(selection.range()).as(description).isEqualTo(expected);
    }
}
