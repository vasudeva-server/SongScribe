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
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.ui.action.Actions;
import songscribe.ui.edit.GraceModeManager;
import songscribe.undo.UndoController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * Grace entry from the press that places a grace note to the click that places its host, with
 * real mouse events. A grace note whose entry ends without a host never stays on the line, and a
 * grace note pressed in front of an existing pair forms a second pair in front of it. Once a host
 * is placed, the toolbar shows the duration that is current.
 */
class GraceEntryTest extends E2ETest {

    private static final int MIDDLE_STAFF_LINE = 0;

    /** A staff position other than the middle line, so a host never sounds its grace note's pitch. */
    private static final int HOST_STAFF_POSITION = 2;

    /** A staff position for the second pair's host, distinct from both other positions. */
    private static final int SECOND_HOST_STAFF_POSITION = -2;

    private static final int FIRST_LINE = 0;

    /** How far left of the press a drag ends, enough to leave the slot it pressed in. */
    private static final int DRAG_LEFT_VIEW_PX = 40;

    /** A line with room at its start for a grace note but not for its host. */
    private static final String FULL_LINE_FIXTURE = "full-line";

    private static final int NOTES_IN_A_PAIR = 2;

    private static final String GRACE_EIGHTH_BUTTON = "duration-grace-eighth";

    private static final String QUARTER_BUTTON = "duration-quarter";

    @Test
    void testGraceEntryThatEndsWithoutAHostLeavesNoGraceNote() {
        resetSong();
        buildNotes(Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        var before = lineElements();

        selectGraceEighth();
        var press = insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE);
        robot.pressMouse(press, LEFT_BUTTON);
        holdForADrag();
        robot.moveMouse(new Point(press.x - DRAG_LEFT_VIEW_PX, press.y));
        pause();
        robot.releaseMouseButtons();
        pause();
        performLayout(FIRST_LINE);

        assertThat(lineElements())
            .as("a grace note pressed and then dragged away is removed on release")
            .containsExactlyElementsOf(before);

        selectGraceEighth();
        clickAt(insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        performLayout(FIRST_LINE);
        assertThat(lineElements())
            .as("a click places a grace note")
            .hasSize(before.size() + 1)
            .anyMatch(element -> element.getType() == ElementType.GRACE_QUAVER);

        pressKey(KeyEvent.VK_ESCAPE, 0);
        performLayout(FIRST_LINE);

        assertThat(lineElements())
            .as("Escape before the host is placed removes the grace note")
            .containsExactlyElementsOf(before);

        loadFixture(FULL_LINE_FIXTURE);
        enterEditMode();
        var filled = lineElements();
        var undoLabel = undoLabel();

        selectGraceEighth();
        clickAt(insertionPointBefore(FIRST_LINE, 0, MIDDLE_STAFF_LINE));
        var dialog = awaitDialog(Strings.get(Strings.ALERT_TITLE_INSERT_ERROR));
        dialog.optionPane().requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM));
        dialog.optionPane().okButton().click();
        robot.waitForIdle();
        performLayout(FIRST_LINE);

        assertThat(lineElements())
            .as("a grace note whose host has no room is removed")
            .containsExactlyElementsOf(filled);
        assertThat(undoLabel()).as("the refused grace note leaves no undo step").isEqualTo(undoLabel);
    }

    @Test
    void testAGraceNotePressedBeforeAPairFormsASecondPairAndTheSlotInsideThePairIsRefused() {
        resetSong();
        selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        clickAt(insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        performLayout(FIRST_LINE);
        clickAt(insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));
        performLayout(FIRST_LINE);

        var firstPair = lineNotes();
        assertThat(firstPair).as("the line holds one grace-host pair").hasSize(NOTES_IN_A_PAIR);
        assertThat(firstPair.getFirst().getType()).isEqualTo(ElementType.GRACE_QUAVER);
        assertThat(GuiActionRunner.execute(() -> Actions.DURATION_ACTION_GROUP.getSelected()))
            .as("the host leaves the crotchet as the current duration")
            .isSameAs(Actions.QUARTER_NOTE_ACTION);
        assertThat(isButtonSelected(GRACE_EIGHTH_BUTTON))
            .as("the toolbar does not show the grace eighth once the host is placed")
            .isFalse();
        assertThat(isButtonSelected(QUARTER_BUTTON)).as("the toolbar shows the current duration").isTrue();

        selectGraceEighth();

        var score = scoreView();
        robot.moveMouse(insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        robot.waitForIdle();
        var withMarker = capture(score);
        robot.moveMouse(window.target().getLocationOnScreen());
        robot.waitForIdle();
        var withoutMarker = capture(score);
        assertThat(samePixels(withMarker, withoutMarker))
            .as("the capture shows the insertion marker of a slot that accepts a grace note")
            .isFalse();

        var insidePair = midpoint(FIRST_LINE, 0, 1);
        robot.moveMouse(insidePair);
        robot.waitForIdle();
        assertThat(samePixels(capture(score), withoutMarker))
            .as("no insertion marker shows in the slot between a grace note and its host")
            .isTrue();

        clickAt(insidePair);
        performLayout(FIRST_LINE);
        assertThat(lineNotes()).as("a press inside the pair inserts nothing").containsExactlyElementsOf(firstPair);

        selectGraceEighth();
        clickAt(insertionPointBefore(FIRST_LINE, 0, MIDDLE_STAFF_LINE));
        performLayout(FIRST_LINE);
        assertThat(lineNotes())
            .as("a press in front of the pair places a grace note there")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.GRACE_QUAVER, ElementType.CROTCHET);
        clickAt(insertionPointBefore(FIRST_LINE, 1, SECOND_HOST_STAFF_POSITION));
        performLayout(FIRST_LINE);

        var elements = lineNotes();
        assertThat(elements)
            .as("the press and the click form a second grace-host pair")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.CROTCHET, ElementType.GRACE_QUAVER, ElementType.CROTCHET);
        assertThat(elements.subList(NOTES_IN_A_PAIR, NOTES_IN_A_PAIR * 2))
            .as("the first pair is unchanged, after the second")
            .containsExactlyElementsOf(firstPair);
    }

    /** Holds the pressed button long enough for grace mode to read the next move as a drag. */
    private void holdForADrag() {
        robot.waitForIdle();

        try {
            Thread.sleep(GraceModeManager.MIN_DRAG_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Selects the grace eighth duration unless its toolbar button is already selected. */
    private void selectGraceEighth() {
        if (!isButtonSelected(GRACE_EIGHTH_BUTTON)) {
            selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        }

        assertThat(isButtonSelected(GRACE_EIGHTH_BUTTON)).as("the grace eighth duration is selected").isTrue();
    }

    private boolean isButtonSelected(String name) {
        var button = findButtonByName(name);

        return Boolean.TRUE.equals(GuiActionRunner.execute(button::isSelected));
    }

    private static String undoLabel() {
        return Objects.requireNonNull(GuiActionRunner.execute(UndoController::undoLabel));
    }

    private List<StaffElement> lineNotes() {
        return lineElements().stream().filter(NoteElement.class::isInstance).toList();
    }

    private List<StaffElement> lineElements() {
        return Objects.requireNonNull(
            GuiActionRunner.execute(() -> List.copyOf(song().getLine(FIRST_LINE).getElements())));
    }
}
