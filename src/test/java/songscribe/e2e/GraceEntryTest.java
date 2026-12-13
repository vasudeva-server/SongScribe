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

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.ui.action.Actions;
import songscribe.ui.edit.GraceModeManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * Grace entry from the press that places a grace note to the click that places its host, with
 * real mouse events. A grace note whose entry ends without a host never stays on the line, and a
 * grace note pressed in front of an existing pair forms a second pair in front of it. Once a host
 * is placed, the toolbar shows the duration that is current.
 */
class GraceEntryTest extends E2ETest {

    /** A staff position other than the middle line, so a host never sounds its grace note's pitch. */
    private static final int HOST_STAFF_POSITION = 2;

    /** A staff position for the second pair's host, distinct from both other positions. */
    private static final int SECOND_HOST_STAFF_POSITION = -2;

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    /** How far left of the press a drag ends, enough to leave the slot it pressed in. */
    private static final int DRAG_LEFT_VIEW_PX = 40;

    /** A line with room at its start for a grace note but not for its host. */
    private static final String FULL_LINE_FIXTURE = "full-line";

    /** A grace eighth note at staff position 0 and its host, a quarter note at staff position 2. */
    private static final String GRACE_PAIR_FIXTURE = "grace-pair";

    private static final int NOTES_IN_A_PAIR = 2;

    private static final String GRACE_EIGHTH_BUTTON = "duration-grace-eighth";

    private static final String QUARTER_BUTTON = "duration-quarter";

    private final DialogDriver dialogs = new DialogDriver(app);

    @Test
    void testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease() {
        score.loadFixture(ScoreDriver.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        var press = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        app.robot().pressMouse(press, LEFT_BUTTON);
        holdForADrag();
        app.robot().moveMouse(new Point(press.x - DRAG_LEFT_VIEW_PX, press.y));
        app.pause();
        app.robot().releaseMouseButtons();
        app.pause();
        score.performLayout(FIRST_LINE);

        assertThat(score.elementsOf(FIRST_LINE))
            .as("a grace note pressed and then dragged away is removed on release")
            .containsExactlyElementsOf(before);
    }

    @Test
    void testEscapeBeforeTheHostRemovesTheGraceNote() {
        score.loadFixture(ScoreDriver.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.performLayout(FIRST_LINE);
        assertThat(score.elementsOf(FIRST_LINE))
            .as("a click places a grace note")
            .hasSize(before.size() + 1)
            .anyMatch(element -> element.getType() == ElementType.GRACE_QUAVER);

        app.pressKey(KeyEvent.VK_ESCAPE, 0);
        score.performLayout(FIRST_LINE);

        assertThat(score.elementsOf(FIRST_LINE))
            .as("Escape before the host is placed removes the grace note")
            .containsExactlyElementsOf(before);
    }

    @Test
    void testAGraceNoteWhoseHostHasNoRoomIsRemovedWithAnAlertAndNoUndoStep() {
        score.loadFixture(FULL_LINE_FIXTURE);
        score.enterEditMode();
        var filled = score.elementsOf(FIRST_LINE);
        var undoLabel = UndoDriver.undoLabel();

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPointBefore(FIRST_LINE, 0, ScoreDriver.MIDDLE_STAFF_LINE));
        var optionPane = dialogs.awaitAlert();
        optionPane.requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM));
        optionPane.okButton().click();
        app.robot().waitForIdle();
        score.performLayout(FIRST_LINE);

        assertThat(score.elementsOf(FIRST_LINE))
            .as("a grace note whose host has no room is removed")
            .containsExactlyElementsOf(filled);
        assertThat(UndoDriver.undoLabel()).as("the refused grace note leaves no undo step").isEqualTo(undoLabel);
    }

    @Test
    void testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote() {
        score.newSong();
        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.performLayout(FIRST_LINE);
        app.clickAt(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));
        score.performLayout(FIRST_LINE);

        var pair = lineNotes();
        assertThat(pair).as("the line holds one grace-host pair").hasSize(NOTES_IN_A_PAIR);
        assertThat(pair.getFirst().getType()).isEqualTo(ElementType.GRACE_QUAVER);
        assertThat(GuiActionRunner.execute(() -> Actions.DURATION_ACTION_GROUP.getSelected()))
            .as("the host leaves the crotchet as the current duration")
            .isSameAs(Actions.QUARTER_NOTE_ACTION);
        assertThat(isButtonSelected(GRACE_EIGHTH_BUTTON))
            .as("the toolbar does not show the grace eighth once the host is placed")
            .isFalse();
        assertThat(isButtonSelected(QUARTER_BUTTON)).as("the toolbar shows the current duration").isTrue();
    }

    @Test
    void testNoMarkerShowsInTheSlotInsideAPairAndAMarkerShowsInASlotThatAcceptsAGraceNote() {
        score.loadFixture(GRACE_PAIR_FIXTURE);
        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);

        var scoreView = score.scoreView();
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        app.robot().waitForIdle();
        var withMarker = PixelCapture.capture(scoreView);
        app.robot().moveMouse(app.window().target().getLocationOnScreen());
        app.robot().waitForIdle();
        var withoutMarker = PixelCapture.capture(scoreView);
        assertThat(PixelCapture.samePixels(withMarker, withoutMarker))
            .as("the capture shows the insertion marker of a slot that accepts a grace note")
            .isFalse();

        app.robot().moveMouse(score.midpoint(FIRST_LINE, 0, 1));
        app.robot().waitForIdle();
        assertThat(PixelCapture.samePixels(PixelCapture.capture(scoreView), withoutMarker))
            .as("no insertion marker shows in the slot between a grace note and its host")
            .isTrue();
    }

    @Test
    void testAPressInsideAPairInsertsNothing() {
        score.loadFixture(GRACE_PAIR_FIXTURE);
        var pair = lineNotes();

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.midpoint(FIRST_LINE, 0, 1));
        score.performLayout(FIRST_LINE);

        assertThat(lineNotes()).as("a press inside the pair inserts nothing").containsExactlyElementsOf(pair);
    }

    @Test
    void testAPressInFrontOfAPairFormsASecondPair() {
        score.loadFixture(GRACE_PAIR_FIXTURE);
        var firstPair = lineNotes();

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPointBefore(FIRST_LINE, 0, ScoreDriver.MIDDLE_STAFF_LINE));
        score.performLayout(FIRST_LINE);
        assertThat(lineNotes())
            .as("a press in front of the pair places a grace note there")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.GRACE_QUAVER, ElementType.CROTCHET);
        app.clickAt(score.insertionPointBefore(FIRST_LINE, 1, SECOND_HOST_STAFF_POSITION));
        score.performLayout(FIRST_LINE);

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
        app.robot().waitForIdle();

        try {
            Thread.sleep(GraceModeManager.MIN_DRAG_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean isButtonSelected(String name) {
        var button = app.findButtonByName(name);

        return Boolean.TRUE.equals(GuiActionRunner.execute(button::isSelected));
    }

    private List<StaffElement> lineNotes() {
        return score.elementsOf(FIRST_LINE).stream().filter(NoteElement.class::isInstance).toList();
    }
}
