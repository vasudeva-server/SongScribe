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

import org.assertj.swing.fixture.JListFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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

    /** A note with no lyric, a left repeat with no right repeat, and a rest. */
    private static final String OPEN_REPEAT_FIXTURE = "note-open-repeat-rest";

    /** The fixture's first line, then more lines than the score view shows at once. */
    private static final String MANY_LINES_FIXTURE = "open-repeat-above-many-lines";

    private static final String TIED_NOTES_FIXTURE = "two-tied-notes";

    private static final int NOTE = 0;
    private static final int REPEAT = 1;
    private static final int REST = 2;

    private static final int NOTE_AFTER_REST = 3;

    private static final int NOTE_BEFORE_REST_BETWEEN_TIED_NOTES = 1;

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
        score.loadFixture(MANY_LINES_FIXTURE);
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
        score.loadFixture(MANY_LINES_FIXTURE);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y + line.height));

        panel.clickRow(repeatRow);

        assertWholeLineInView("a click on a row whose line is out of view");
    }

    @Test
    void testAClickOnARowWhoseLineIsPartlyInViewScrollsTheWholeLineIntoView() {
        score.loadFixture(MANY_LINES_FIXTURE);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y + line.height / 2));

        panel.clickRow(repeatRow);

        assertWholeLineInView("a click on a row whose line is partly in view");
    }

    @Test
    void testAClickOnARowWhoseLineIsWhollyInViewDoesNotScroll() {
        score.loadFixture(MANY_LINES_FIXTURE);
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
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var highestZoom = Actions.ZOOM_LEVEL_ACTIONS.stream()
            .max(Comparator.comparingInt(ZoomLevelAction::getZoomPercent))
            .orElseThrow();

        app.pressShortcut(highestZoom);
        score.performLayout(LINE);

        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y));
        assertThat(score.elementBoundsInView(LINE, REPEAT).getMaxX()).as("the zoom puts the repeat right of the view")
            .isGreaterThan(score.viewRect().getMaxX());

        panel.clickRow(repeatRow);

        var repeat = score.elementBoundsInView(LINE, REPEAT);
        var view = score.viewRect();
        assertThat(view.x <= repeat.x && repeat.getMaxX() <= view.getMaxX())
            .as("the score scrolls the repeat into view").isTrue();
    }

    @Test
    void testAZoomClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.pressShortcut(Actions.ZOOM_IN_ACTION);

        panel.assertNoRowSelectedAndNoToolTip("after a zoom");
    }

    @Test
    void testHidingAndShowingThePanelClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertThat(MessagesPanelDriver.isMessagesPanelVisible()).as("the shortcut hides the panel").isFalse();
        app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);

        panel.assertNoRowSelectedAndNoToolTip("after the panel is hidden and shown");
    }

    @Test
    void testThePointerLeavingTheListClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        panel.movePointerOutOfTheList();

        panel.assertNoRowSelectedAndNoToolTip("after the pointer leaves the list");
    }

    @Test
    void testAnUndoThatKeepsTheRowClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        score.insertQuarterRestAt(LINE, score.insertionPoint(LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        panel.showMessagesPanel();

        var rowsBeforeUndo = panel.rowCount();
        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        app.clickMenuItem(Actions.UNDO_ACTION);

        assertThat(panel.rowCount()).as("the Undo of the rest keeps every row").isEqualTo(rowsBeforeUndo);
        panel.assertNoRowSelectedAndNoToolTip("after an Undo that keeps the row");
    }

    @Test
    void testAnUndoThatRemovesTheRowClearsTheSelectionAndHidesTheToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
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
        score.loadFixture(TIED_NOTES_FIXTURE);
        score.insertQuarterRestAt(LINE,
            score.insertionPointBefore(LINE, NOTE_BEFORE_REST_BETWEEN_TIED_NOTES, ScoreDriver.MIDDLE_STAFF_LINE));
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
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isRepeatMark));
        var calloutText = panel.showingToolTipText();
        panel.movePointerOutOfTheList();

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(score.noteScreenPosition(LINE, REPEAT));

        assertThat(panel.showingToolTipText()).as("a hover on the repeat shows what its row's tooltip shows")
            .isEqualTo(calloutText);
    }

    @Test
    void testAZoomHidesTheHoverToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(score.noteScreenPosition(LINE, REPEAT));
        app.pressShortcut(Actions.ZOOM_IN_ACTION);

        panel.assertNoToolTipShows("after a zoom");
    }

    @Test
    void testDeleteHidesTheHoverToolTip() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);
        panel.showMessagesPanel();

        score.enterSelectMode();
        app.clickAt(score.noteScreenPosition(LINE, REST));
        var elementsBeforeDelete = score.elementCount(LINE);
        panel.hoverUntilAToolTipShows(panel.missingLyricScreenPoint(LINE, NOTE));
        app.pressKey(KeyEvent.VK_DELETE, 0);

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
