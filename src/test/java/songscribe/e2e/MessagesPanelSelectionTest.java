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
import java.util.Comparator;
import javax.swing.KeyStroke;

import org.assertj.swing.fixture.JListFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ZoomLevelAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A selected lint row in the Messages panel shows the tooltip of its mark in the score and brings
 * the mark's line into view; anything that hides the tooltip clears the selection. Where the
 * tooltip goes is unit-tested in {@code LintToolTipPlacementTest}.
 */
class MessagesPanelSelectionTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    /** The index of a note that a test inserts at the end of {@link SongFixture#NOTE_OPEN_REPEAT_REST}. */
    private static final int NOTE_AFTER_REST = 3;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    private enum Gesture {
        CLICK("a click on a row", false),
        SHIFT_CLICK("a Shift-click on another row", false),
        COMMAND_CLICK("a Command-click on another row", false),
        DOWN("Down", false),
        UP("Up", true);

        private final String description;
        private final boolean startsOnSecondRow;

        Gesture(String description, boolean startsOnSecondRow) {
            this.description = description;
            this.startsOnSecondRow = startsOnSecondRow;
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Gesture.class)
    void testAGestureSelectsAnotherRowAloneAndShowsItsToolTip(Gesture gesture) {
        score.loadFixture(SongFixture.OPEN_REPEAT_ABOVE_MANY_LINES);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var lyricRow = panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark);
        var firstRow = Math.min(repeatRow, lyricRow);
        var secondRow = Math.max(repeatRow, lyricRow);
        var startRow = gesture.startsOnSecondRow ? secondRow : firstRow;
        var targetRow = gesture.startsOnSecondRow ? firstRow : secondRow;

        panel.clickRow(startRow);
        perform(gesture, targetRow);

        assertSelectedWithItsToolTip(targetRow, gesture.description);
    }

    @Test
    void testAClickOnARowWhoseLineIsOutOfViewScrollsTheWholeLineIntoView() {
        score.loadFixture(SongFixture.OPEN_REPEAT_ABOVE_MANY_LINES);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y + line.height));

        assertThat(score.viewRect().intersects(score.lineBoundsInView(LINE)))
            .as("the line is wholly out of view before the click").isFalse();

        panel.clickRow(repeatRow);

        assertWholeLineInView("a click on a row whose line is out of view");
    }

    @Test
    void testAClickOnARowWhoseLineIsPartlyInViewScrollsTheWholeLineIntoView() {
        score.loadFixture(SongFixture.OPEN_REPEAT_ABOVE_MANY_LINES);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y + line.height / 2));

        var lineAfterScroll = score.lineBoundsInView(LINE);
        var viewAfterScroll = score.viewRect();
        assertThat(viewAfterScroll.intersects(lineAfterScroll) && !viewAfterScroll.contains(lineAfterScroll))
            .as("the line is partly in view before the click").isTrue();

        panel.clickRow(repeatRow);

        assertWholeLineInView("a click on a row whose line is partly in view");
    }

    @Test
    void testAClickOnARowWhoseLineIsWhollyInViewDoesNotScroll() {
        score.loadFixture(SongFixture.OPEN_REPEAT_ABOVE_MANY_LINES);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        score.scrollViewTo(new Point(0, score.lineBoundsInView(LINE).y));
        var positionInView = score.viewRect().getLocation();

        panel.clickRow(repeatRow);

        assertThat(score.viewRect().getLocation()).as("a click on a row whose line is in view does not scroll")
            .isEqualTo(positionInView);
    }

    @Test
    void testARowWhoseMarkIsRightOfTheViewScrollsTheMarkIntoView() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var highestZoom = Actions.ZOOM_LEVEL_ACTIONS.stream()
            .max(Comparator.comparingInt(ZoomLevelAction::getZoomPercent))
            .orElseThrow();

        app.pressShortcut(highestZoom);

        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y));
        var repeatLocation = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);
        assertThat(score.elementBoundsInView(repeatLocation).getMaxX()).as("the zoom puts the repeat right of the view")
            .isGreaterThan(score.viewRect().getMaxX());

        panel.clickRow(repeatRow);

        var repeat = score.elementBoundsInView(repeatLocation);
        var view = score.viewRect();
        assertThat(view.x <= repeat.x && repeat.getMaxX() <= view.getMaxX())
            .as("the score scrolls the repeat into view").isTrue();
    }

    @Test
    void testAZoomClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.pressShortcut(Actions.ZOOM_IN_ACTION);

        panel.assertNoRowSelectedAndNoToolTip("after a zoom");
    }

    @Test
    void testHidingAndShowingThePanelClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertThat(panel.isMessagesPanelVisible()).as("the shortcut hides the panel").isFalse();
        app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);

        panel.assertNoRowSelectedAndNoToolTip("after the panel is hidden and shown");
    }

    @Test
    void testThePointerLeavingTheListClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        panel.movePointerOutOfTheList();

        panel.assertNoRowSelectedAndNoToolTip("after the pointer leaves the list");
    }

    @Test
    void testASwitchToAnotherApplicationClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        panel.clickRow(repeatRow);
        assertSelectedWithItsToolTip(repeatRow, "a click on a row");
        app.switchToOtherApplicationAndBack();

        panel.assertNoRowSelectedAndNoToolTip("after a switch to another application and back");
    }

    @Test
    void testAnUndoThatKeepsTheRowClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        score.insertQuarterRestAt(score.insertionPoint(LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        panel.showMessagesPanel();

        var rowsBeforeUndo = panel.rowCount();
        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.clickMenuItem(Actions.UNDO_ACTION);

        assertThat(panel.rowCount()).as("the Undo of the rest keeps every row").isEqualTo(rowsBeforeUndo);
        panel.assertNoRowSelectedAndNoToolTip("after an Undo that keeps the row");
    }

    @Test
    void testAnUndoThatRemovesTheRowClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        score.buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, ScoreDriver.MIDDLE_STAFF_LINE);
        panel.showMessagesPanel();

        var insertedNote = score.elementsOf(LINE).get(NOTE_AFTER_REST);
        var insertedNoteRow = panel.lintRowOf(
            mark -> MessagesPanelDriver.isMissingLyricMark(mark) && mark.element() == insertedNote);
        var rowsBeforeUndo = panel.rowCount();
        panel.clickRow(insertedNoteRow);
        app.clickMenuItem(Actions.UNDO_ACTION);

        assertThat(panel.rowCount()).as("the Undo of the note removes its row").isEqualTo(rowsBeforeUndo - 1);
        panel.assertNoRowSelectedAndNoToolTip("after an Undo that removes the row");
    }

    @Test
    void testSelectingAChangeRowHidesTheToolTipAndKeepsTheChangeRowSelected() {
        score.loadFixture(SongFixture.TWO_TIED_NOTES);
        score.insertQuarterRestAt(score.insertionPointBefore(
            SongFixture.TWO_TIED_NOTES.at(Place.SECOND_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));
        panel.showMessagesPanel();

        assertThat(panel.changeRowCount()).as("the rest between the tied notes breaks the tie, a change row")
            .isPositive();
        var changeRow = 0;
        var lintRow = panel.changeRowCount();

        panel.clickRow(lintRow);
        assertThat(panel.showingToolTips()).as("the lint row shows its tooltip").hasSize(1);

        panel.clickRow(changeRow);
        assertThat(panel.selectedRows()).as("the change row is selected").containsExactly(changeRow);
        panel.assertNoToolTipShows("after a change row is selected");
    }

    @Test
    void testAHoverToolTipShowsTheTextOfTheRowsToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        var calloutText = panel.showingToolTipText();
        panel.movePointerOutOfTheList();

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(score.elementScreenPoint(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT)));

        assertThat(panel.showingToolTipText()).as("a hover on the repeat shows what its row's tooltip shows")
            .isEqualTo(calloutText);
    }

    @Test
    void testAZoomHidesTheHoverToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(score.elementScreenPoint(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT)));
        app.pressShortcut(Actions.ZOOM_IN_ACTION);

        panel.assertNoToolTipShows("after a zoom");
    }

    @Test
    void testDeleteHidesTheHoverToolTip() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        panel.showMessagesPanel();

        score.enterSelectMode();
        app.clickAt(score.elementScreenPoint(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REST)));
        var elementsBeforeDelete = score.elementCount(LINE);
        panel.hoverUntilAToolTipShows(
            panel.missingLyricScreenPoint(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.FIRST_NOTE)));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));

        assertThat(score.elementCount(LINE)).as("Delete removes the selected rest")
            .isEqualTo(elementsBeforeDelete - 1);
        panel.assertNoToolTipShows("after Delete");
    }

    private void perform(Gesture gesture, int targetRow) {
        switch (gesture) {
            case CLICK -> panel.clickRow(targetRow);
            case SHIFT_CLICK -> app.shiftClickAt(panel.rowScreenPoint(targetRow));
            case COMMAND_CLICK -> app.menuShortcutClickAt(panel.rowScreenPoint(targetRow));
            case DOWN -> pressListKey(KeyEvent.VK_DOWN);
            case UP -> pressListKey(KeyEvent.VK_UP);
        }
    }

    private void pressListKey(int keyCode) {
        new JListFixture(app.robot(), panel.reportList()).pressAndReleaseKeys(keyCode);
        app.pause();
    }

    private void assertSelectedWithItsToolTip(int row, String gesture) {
        assertThat(panel.selectedRows()).as(gesture + " selects that row alone").containsExactly(row);
        assertThat(panel.showingToolTipText()).as(gesture + " shows the tooltip of that row's mark")
            .isEqualTo(MessagesPanelDriver.toolTipTextOf(panel.findingOfRow(row)));
    }

    private void assertWholeLineInView(String gesture) {
        var line = score.lineBoundsInView(LINE);
        var view = score.viewRect();

        assertThat(view.y <= line.y && line.getMaxY() <= view.getMaxY())
            .as(gesture + " scrolls the whole line into view").isTrue();
    }
}
