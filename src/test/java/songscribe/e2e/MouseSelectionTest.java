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
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;

/**
 * A press with Shift down on an element of the line that holds the selected range keeps the
 * selection. Every other press replaces it. During a drag, the commands follow the notes that the
 * band covers.
 */
class MouseSelectionTest extends E2ETest {

    /** How far to each side of the press the edge of the selection band is looked for. */
    private static final int BAND_EDGE_REACH_VIEW_PX = 3;

    /** How many staff positions down a note is dragged. */
    private static final int DRAGGED_STAFF_POSITIONS = 2;

    private final UndoDriver undo = new UndoDriver(app);

    @Test
    void testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        score.selectRange(firstNote, fixture.at(Place.SECOND_NOTE));

        app.clickAt(score.elementScreenPoint(firstNote));

        assertSelected("only the clicked note is selected", ElementRange.single(firstNote.elementIndex()));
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

    @Test
    void testADragInSelectModeDrawsTheSelectionBandFromThePress() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.enterSelectMode();
        var press = score.insertionPoint(ScoreDriver.FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        var lineComponent = score.lineComponentOf(ScoreDriver.FIRST_LINE);
        var bandEdge = AppDriver.readOnEventThread(() -> {
            var pressInLine = new Point(press);
            SwingUtilities.convertPointFromScreen(pressInLine, lineComponent);

            return new Rectangle(
                pressInLine.x - BAND_EDGE_REACH_VIEW_PX, 0, BAND_EDGE_REACH_VIEW_PX * 2, lineComponent.getHeight());
        });
        assertThat(containsColor(capture(lineComponent), bandEdge, ScoreColors.getSelectionColor()))
            .as("no band shows before the drag").isFalse();

        app.robot().pressMouse(press, LEFT_BUTTON);

        try {
            app.pause();
            app.robot().moveMouse(score.elementScreenPoint(fixture.at(Place.SECOND_NOTE)));
            app.pause();

            assertThat(containsColor(capture(lineComponent), bandEdge, ScoreColors.getSelectionColor()))
                .as("the band's edge is drawn where the button was pressed").isTrue();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }
    }

    @Test
    void testDeleteIsDisabledWhenADragIsTakenBackOffEveryNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.enterSelectMode();
        var pastTheLastNote = score.insertionPoint(ScoreDriver.FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);

        app.robot().pressMouse(pastTheLastNote, LEFT_BUTTON);

        try {
            app.pause();
            app.robot().moveMouse(score.elementScreenPoint(fixture.at(Place.SECOND_NOTE)));
            app.pause();
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));

            assertThat(isDeleteEnabled()).as("Delete is on while a note is selected").isTrue();

            app.robot().moveMouse(pastTheLastNote);
            app.pause();

            assertThat(score.wholeSelection()).as("nothing is selected").isNull();
            assertThat(isDeleteEnabled()).as("Delete is off when nothing is selected").isFalse();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }
    }

    private static boolean isDeleteEnabled() {
        return AppDriver.readOnEventThread(() -> AppDriver.actions().deleteAction.isEnabled());
    }

    @Test
    void testADragOfANoteMovesItsPitchAndUndoPutsItBack() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.enterSelectMode();
        var note = fixture.at(Place.FIRST_NOTE);
        var before = score.staffPositionOf(note);
        var from = score.elementScreenPoint(note);

        app.drag(from, score.pointStaffPositionsAway(from, DRAGGED_STAFF_POSITIONS));

        assertThat(score.staffPositionOf(note))
            .as("the note takes the pitch it was dragged to")
            .isEqualTo(new StaffPosition(before.value() + DRAGGED_STAFF_POSITIONS));

        undo.undo();

        assertThat(score.staffPositionOf(note)).as("undo restores the pitch").isEqualTo(before);
    }

    private void assertSelected(String description, ElementRange expected) {
        var selection = score.selection();
        assertThat(selection).as(description).isNotNull();
        assertThat(selection.range()).as(description).isEqualTo(expected);
    }
}
