/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.e2e;

import java.awt.Point;
import java.awt.event.KeyEvent;
import java.util.Comparator;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JListFixture;
import org.junit.jupiter.api.Test;

import songscribe.ui.ZoomController;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ZoomLevelAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A selected lint row in the Messages panel shows the tooltip of its mark in the score and brings
 * the mark's line into view; anything that hides the tooltip clears the selection. Where the
 * tooltip goes is unit-tested in {@code LintToolTipPlacementTest}.
 */
class MessagesPanelSelectionTest extends MessagesPanelE2ETest {

    @Test
    void testSelectingALintRowShowsItsToolTipAndRevealsItsLine() {
        buildANoteAnOpenRepeatAndARest();
        showMessagesPanel();
        addLinesUntilTheFirstLineCanScrollOutOfView();

        var repeatRow = lintRowOf(MessagesPanelE2ETest::isRepeatMark);
        var lyricRow = lintRowOf(MessagesPanelE2ETest::isMissingLyricMark);
        var line = lineBoundsInView(LINE);

        scrollViewTo(new Point(0, line.y + line.height));
        clickRow(repeatRow);
        assertSelectedWithItsToolTip(repeatRow, "a click on a row");
        assertWholeLineInView("a click on a row whose line is out of view");

        shiftClickAt(rowScreenPoint(lyricRow));
        assertSelectedWithItsToolTip(lyricRow, "a Shift-click on another row");

        menuShortcutClickAt(rowScreenPoint(repeatRow));
        assertSelectedWithItsToolTip(repeatRow, "a Command-click on another row");

        var firstRow = Math.min(repeatRow, lyricRow);
        var secondRow = Math.max(repeatRow, lyricRow);
        var listFixture = new JListFixture(robot, reportList());

        clickRow(firstRow);
        listFixture.pressAndReleaseKeys(KeyEvent.VK_DOWN);
        pause();
        assertSelectedWithItsToolTip(secondRow, "Down");
        listFixture.pressAndReleaseKeys(KeyEvent.VK_UP);
        pause();
        assertSelectedWithItsToolTip(firstRow, "Up");

        var positionInView = viewRect().getLocation();
        clickRow(secondRow);
        assertSelectedWithItsToolTip(secondRow, "a click on a row whose line is in view");
        assertThat(viewRect().getLocation()).as("a click on a row whose line is in view does not scroll")
            .isEqualTo(positionInView);

        scrollViewTo(new Point(0, line.y + line.height / 2));
        clickRow(firstRow);
        assertWholeLineInView("a click on a row whose line is partly in view");
    }

    @Test
    void testARowWhoseMarkIsRightOfTheViewScrollsTheMarkIntoView() {
        buildANoteAnOpenRepeatAndARest();
        showMessagesPanel();

        var repeatRow = lintRowOf(MessagesPanelE2ETest::isRepeatMark);
        var zoomPercentBefore = Objects.requireNonNull(GuiActionRunner.execute(() -> ZoomController.getZoomPercent(scoreView())));
        var zoomBefore = zoomLevelAction(zoomPercentBefore);
        var highestZoom = Actions.ZOOM_LEVEL_ACTIONS.stream()
            .max(Comparator.comparingInt(ZoomLevelAction::getZoomPercent))
            .orElseThrow();

        try {
            pressShortcut(highestZoom);
            performLayout(LINE);

            var line = lineBoundsInView(LINE);
            scrollViewTo(new Point(0, line.y));
            assertThat(elementBoundsInView(LINE, REPEAT).getMaxX()).as("the zoom puts the repeat right of the view")
                .isGreaterThan(viewRect().getMaxX());

            clickRow(repeatRow);

            var repeat = elementBoundsInView(LINE, REPEAT);
            var view = viewRect();
            assertThat(view.x <= repeat.x && repeat.getMaxX() <= view.getMaxX())
                .as("the score scrolls the repeat into view").isTrue();
        } finally {
            pressShortcut(zoomBefore);
        }
    }

    private static ZoomLevelAction zoomLevelAction(int zoomPercent) {
        return Actions.ZOOM_LEVEL_ACTIONS.stream()
            .filter(action -> action.getZoomPercent() == zoomPercent)
            .findFirst()
            .orElseThrow(() -> new AssertionError("no shortcut goes back to " + zoomPercent + "%"));
    }

    @Test
    void testEachDismissalClearsTheSelectionAndHidesTheToolTip() {
        buildANoteAnOpenRepeatAndARest();
        showMessagesPanel();

        var repeatRow = lintRowOf(MessagesPanelE2ETest::isRepeatMark);

        clickRow(repeatRow);
        pressShortcut(Actions.ZOOM_IN_ACTION);
        assertNoRowSelectedAndNoToolTip("after a zoom");
        pressShortcut(Actions.ZOOM_OUT_ACTION);

        clickRow(repeatRow);
        pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertThat(isMessagesPanelVisible()).as("the shortcut hides the panel").isFalse();
        pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertNoRowSelectedAndNoToolTip("after the panel is hidden and shown");

        clickRow(repeatRow);
        movePointerOutOfTheList();
        assertNoRowSelectedAndNoToolTip("after the pointer leaves the list");

        var rowsBeforeUndo = rowCount();
        clickRow(repeatRow);
        clickMenuItem(Actions.UNDO_ACTION);
        assertThat(rowCount()).as("the Undo of the rest keeps every row").isEqualTo(rowsBeforeUndo);
        assertNoRowSelectedAndNoToolTip("after an Undo that keeps the row");

        clickRow(repeatRow);
        clickMenuItem(Actions.UNDO_ACTION);
        assertThat(rowCount()).as("the Undo of the repeat removes its row").isEqualTo(rowsBeforeUndo - 1);
        assertNoRowSelectedAndNoToolTip("after an Undo that removes the row");
    }

    @Test
    void testSelectingAChangeRowHidesTheToolTipAndKeepsTheChangeRowSelected() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        selectNote(LINE, 0);
        shiftClickAt(noteScreenPosition(LINE, 1));
        clickAction(Actions.TOGGLE_TIE_ACTION);
        insertQuarterRestAt(insertionPointBefore(LINE, 1, MIDDLE_STAFF_LINE));
        showMessagesPanel();

        assertThat(changeRowCount()).as("the rest between the tied notes breaks the tie, a change row").isPositive();
        var changeRow = 0;
        var lintRow = changeRowCount();

        clickRow(lintRow);
        assertThat(showingToolTips()).as("the lint row shows its tooltip").hasSize(1);

        clickRow(changeRow);
        assertThat(selectedRows()).as("the change row is selected").containsExactly(changeRow);
        assertNoToolTipShows("after a change row is selected");
    }

    @Test
    void testAHoverToolTipShowsTheFindingTextAndHidesOnZoomOrDelete() {
        buildANoteAnOpenRepeatAndARest();
        showMessagesPanel();

        clickRow(lintRowOf(MessagesPanelE2ETest::isRepeatMark));
        var calloutText = showingToolTipText();
        movePointerOutOfTheList();

        enterSelectMode();
        hoverUntilAToolTipShows(noteScreenPosition(LINE, REPEAT));
        assertThat(showingToolTipText()).as("a hover on the repeat shows what its row's tooltip shows")
            .isEqualTo(calloutText);

        pressShortcut(Actions.ZOOM_IN_ACTION);
        assertNoToolTipShows("after a zoom");
        pressShortcut(Actions.ZOOM_OUT_ACTION);
        performLayout(LINE);

        clickAt(noteScreenPosition(LINE, REST));
        var elementsBeforeDelete = elementCount();
        hoverUntilAToolTipShows(missingLyricScreenPoint(LINE, NOTE));
        pressKey(KeyEvent.VK_DELETE, 0);
        assertThat(elementCount()).as("Delete removes the selected rest").isEqualTo(elementsBeforeDelete - 1);
        assertNoToolTipShows("after Delete");
    }

    /**
     * Adds lines below line {@value #LINE} until the view can scroll it out of view.
     */
    private void addLinesUntilTheFirstLineCanScrollOutOfView() {
        while (true) {
            var line = lineBoundsInView(LINE);
            var viewHeight = Objects.requireNonNull(GuiActionRunner.execute(() -> viewport().getView().getHeight()));

            if (viewHeight - (line.y + line.height) >= viewRect().height) {
                return;
            }

            addLineAtEnd();
        }
    }

    private void assertSelectedWithItsToolTip(int row, String gesture) {
        assertThat(selectedRows()).as(gesture + " selects that row alone").containsExactly(row);
        assertThat(showingToolTipText()).as(gesture + " shows the tooltip of that row's mark")
            .isEqualTo(toolTipTextOf(findingOfRow(row)));
    }

    private void assertWholeLineInView(String gesture) {
        var line = lineBoundsInView(LINE);
        var view = viewRect();

        assertThat(view.y <= line.y && line.getMaxY() <= view.getMaxY())
            .as(gesture + " scrolls the whole line into view").isTrue();
    }

    private int elementCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(LINE).effectiveElementCount()));
    }
}
