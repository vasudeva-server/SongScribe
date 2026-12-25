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

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JListFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.e2e.SongFixture.Place;
import songscribe.lint.LintMark;
import songscribe.ui.Appearance;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ReportStatus;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;
import static songscribe.e2e.PixelCapture.samePixels;

/**
 * The Messages panel, what it lists and what a lint finding does in the score and to the window.
 * <p>
 * A selected lint row shows the tooltip of its mark in the score and brings the mark's line into
 * view; anything that hides the tooltip clears the selection. Where the tooltip goes is unit-tested
 * in {@code LintToolTipPlacementTest}.
 * <p>
 * A lint finding draws marks in the score, and the panel lists it. The toolbar's Messages button,
 * the Window menu's Messages item and the keyboard shortcut each show and hide the panel, and the
 * other two follow; the button's icon follows what the panel lists, whether the panel shows or not.
 */
class MessagesPanelTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    /** The index of a note that a test inserts at the end of {@link SongFixture#NOTE_OPEN_REPEAT_REST}. */
    private static final int NOTE_AFTER_REST = 3;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final UndoDriver undo = new UndoDriver(score);
    private final AppearanceDriver appearance = new AppearanceDriver(app);

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    private record HiddenLineCase(
        String description,
        ToIntFunction<Rectangle> scrollPastLineTop,
        BiPredicate<Rectangle, Rectangle> startState,
        String precondition
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<HiddenLineCase> hiddenLineCases() {
        return Stream.of(
            new HiddenLineCase("a click on a row whose line is out of view",
                line -> line.height,
                (view, line) -> !view.intersects(line),
                "the line is wholly out of view before the click"),
            new HiddenLineCase("a click on a row whose line is partly in view",
                line -> line.height / 2,
                (view, line) -> view.intersects(line) && !view.contains(line),
                "the line is partly in view before the click"));
    }

    private enum Control {
        BUTTON,
        MENU_ITEM,
        SHORTCUT
    }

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

    @ParameterizedTest(name = "{0}")
    @MethodSource("hiddenLineCases")
    void testAClickOnARowWhoseLineIsNotWhollyInViewScrollsTheWholeLineIntoView(HiddenLineCase testCase) {
        score.loadFixture(SongFixture.OPEN_REPEAT_ABOVE_MANY_LINES);
        panel.showMessagesPanel();

        var repeatRow = panel.lintRowOf(MessagesPanelDriver::isRepeatMark);
        var line = score.lineBoundsInView(LINE);
        score.scrollViewTo(new Point(0, line.y + testCase.scrollPastLineTop().applyAsInt(line)));

        var lineAfterScroll = score.lineBoundsInView(LINE);
        assertThat(testCase.startState().test(score.viewRect(), lineAfterScroll))
            .as(testCase.precondition()).isTrue();

        panel.clickRow(repeatRow);

        assertWholeLineInView(testCase.description());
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
        score.zoomTo(ZoomPercent.MAX);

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

    @Test
    void testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        app.doubleClickAt(panel.missingLyricScreenPoint(note));

        lyrics.assertEditorOn(note, "a double-click on the \"?\" opens the editor on its note");
        lyrics.closeEditor();
    }

    @Test
    void testALintRowShowsTheHeadingThePlaceAndTheDescriptionOfItsFinding() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var row = panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark);
        var listed = panel.rowAt(row);
        var expected = AppDriver.readOnEventThread(() -> List.of(
            listed.heading(),
            Objects.requireNonNull(listed.location()),
            listed.description()));

        assertThat(panel.drawnTexts(row)).as("the cell draws the texts its row gives").isEqualTo(expected);
    }

    @Test
    void testAChangeRowWithNoPlaceDrawsNoPlaceLine() {
        score.loadFixture(SongFixture.RETIRED_ACCIDENTAL);
        var changeRow = panel.changeRows().getFirst();
        assertThat(GuiActionRunner.execute(changeRow::location)).as("the change has no place").isNull();
        var expected = AppDriver.readOnEventThread(() -> List.of(changeRow.heading(), changeRow.description()));
        var lintRow = panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark);
        assertThat(panel.drawnTexts(lintRow)).as("the shared cell component last drew a place line").hasSize(3);

        assertThat(panel.drawnChangeRows().getFirst())
            .as("the cell draws only the heading and the description of its row").isEqualTo(expected);
    }

    @Test
    void testOpeningAFileWithFindingsShowsTheHiddenPanel() throws Exception {
        score.newSong();
        panel.hideMessagesPanel();

        app.openFile(Fixtures.file(SongFixture.ACCIDENTAL_LOAD.fileName()));

        assertThat(panel.changeRowCount()).as("the load reports no change, so only a finding can open the panel").isZero();
        assertThat(panel.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(panel.rowCount()).as("the panel lists a finding").isGreaterThan(panel.changeRowCount());
    }

    @Test
    void testALintedRepeatBarIsDrawnInTheLintColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        assertThat(barHasColor(ScoreColors.getLintColor())).as("the repeat with a finding is drawn in the lint color")
            .isTrue();
    }

    @Test
    void testASelectedRepeatBarIsDrawnInTheSelectionColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        score.selectNote(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT));

        assertThat(barHasColor(ScoreColors.getSelectionColor())).as("the selected repeat is drawn in the selection color")
            .isTrue();
        assertThat(barHasColor(ScoreColors.getLintColor())).as("the selected repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testAHoveredRepeatBarIsNotDrawnInTheLintColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        score.enterEditMode();
        score.selectRepeat(ElementType.REPEAT_LEFT_RIGHT);
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);
        app.robot().moveMouse(score.elementScreenPoint(repeat));
        app.pause();

        var hovered = GuiActionRunner.execute(PreviewElementManager::getHoveredElementLocation);
        assertThat(hovered).as("the pointer hovers the repeat").isEqualTo(repeat);
        assertThat(barIsDrawn()).as("the hovered repeat is drawn").isTrue();
        assertThat(barHasColor(ScoreColors.getLintColor())).as("the hovered repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor() {
        score.loadFixture(SongFixture.LINT_MARK_OF_EACH_KIND);
        var view = AppDriver.readOnEventThread(() -> score.scoreView().getLocationOnScreen());

        for (var finding : panel.findings()) {
            var mark = finding.mark();

            if (mark instanceof LintMark.Flagged) {
                continue;
            }

            var bounds = panel.markBoundsOnScreen(LINE, mark);
            bounds.translate(-view.x, -view.y);
            // The squiggle of a flagged annotation lies under the text's ink.
            bounds.height *= 2;

            assertThat(containsColor(capture(score.scoreView()), bounds, ScoreColors.getLintColor()))
                .as(mark + " is drawn in the lint color").isTrue();
        }

        assertThat(panel.findings().stream().map(finding -> (Object) finding.mark().getClass()))
            .as("one finding of each kind of mark")
            .containsExactlyInAnyOrder((Object[]) LintMark.class.getPermittedSubclasses());
    }

    /**
     * Whether the line paints a pixel of {@code color} on the repeat of {@link SongFixture#NOTE_OPEN_REPEAT_REST}. The
     * line is captured rather than the score view, because the preview of the hovered repeat lies over that repeat in
     * the score view.
     */
    private boolean barHasColor(Color color) {
        return containsColor(capture(repeatLine()), barBounds(), color);
    }

    /**
     * Whether a column of the repeat's area is painted from its top to its bottom in the line. The line is captured
     * rather than the score view, because the preview of the hovered repeat lies over that repeat in the score view and
     * is itself a full-height bar. Staff lines cross only some rows, so only the barline of the repeat paints such a
     * column.
     */
    private boolean barIsDrawn() {
        var image = capture(repeatLine());
        var bar = barBounds().intersection(new Rectangle(image.getWidth(), image.getHeight()));

        return IntStream.range(bar.x, bar.x + bar.width)
            .anyMatch(x -> IntStream.range(bar.y, bar.y + bar.height).allMatch(y -> image.getRGB(x, y) != 0));
    }

    private LineComponent repeatLine() {
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);

        return AppDriver.readOnEventThread(() -> score.lineComponentOf(repeat.lineIndex()));
    }

    private Rectangle barBounds() {
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);

        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(repeat.lineIndex());
            var layoutResult = lineComponent.requireLayoutResult();
            var rectSs = layoutResult.elementHitRectSs(score.song().elementAt(repeat));

            return score.layoutRectInLine(lineComponent, rectSs);
        });
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Control.class)
    void testEachControlTogglesThePanelAndTheOtherTwoFollow(Control control) {
        score.newSong();
        panel.hideMessagesPanel();
        assertControlsFollow(false, "with the panel hidden");

        toggleWith(control);
        assertControlsFollow(true, "after the control shows the panel");

        toggleWith(control);
        assertControlsFollow(false, "after the control hides the panel");
    }

    @Test
    void testTheStatusIconsDiffer() {
        var statuses = ReportStatus.values();

        for (var first = 0; first < statuses.length; first++) {
            for (var second = first + 1; second < statuses.length; second++) {
                assertThat(samePixels(referenceIcon(statuses[first]), referenceIcon(statuses[second])))
                    .as("the icons of " + statuses[first] + " and " + statuses[second] + " differ").isFalse();
            }
        }
    }

    @ParameterizedTest(name = "{0}, panel shown: {1}")
    @MethodSource("statusesWithPanelStates")
    void testTheIconShowsTheStatusOfTheSong(ReportStatus status, boolean panelShown) {
        showStatus(status);
        setPanelShown(panelShown);

        assertIcon(status, "a song with the status " + status);
    }

    private static Stream<Arguments> statusesWithPanelStates() {
        return Stream.of(ReportStatus.values())
            .flatMap(status -> Stream.of(true, false).map(shown -> Arguments.of(status, shown)));
    }

    @Test
    void testUndoOfTheDeletionBringsTheFindingsIconBack() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
        deleteTheFirstNote();

        undo.undo();

        assertIcon(ReportStatus.FINDINGS, "after Undo restores the note with no lyric");
    }

    @Test
    void testALyricOnTheNoteWithoutOneBringsTheEmptyIconBack() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);

        lyrics.openLyricEditorOn(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

        assertIcon(ReportStatus.EMPTY, "after the last finding is removed, with no change");
    }

    /** The icons with no color of their own follow the theme; the findings icon stays red. */
    @ParameterizedTest(name = "{0}")
    @EnumSource(ReportStatus.class)
    void testTheStatusIconFollowsTheThemeUnlessItHasItsOwnColor(ReportStatus status) {
        showStatus(status);

        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            assertIcon(status, "in the light theme");
            var light = referenceIcon(status);

            appearance.switchTo(Appearance.DARK);
            assertIcon(status, "in the dark theme");

            assertThat(samePixels(light, referenceIcon(status))).as("the icon is the same in both themes")
                .isEqualTo(status == ReportStatus.FINDINGS);
        });
    }

    private void showStatus(ReportStatus status) {
        switch (status) {
            case EMPTY -> score.newSong();
            case FINDINGS -> score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
            case CHANGES -> {
                score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
                deleteTheFirstNote();
            }
        }
    }

    private void deleteTheFirstNote() {
        var firstNote = SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(firstNote);
        app.clickMenuItem(Actions.DELETE_ACTION);

        assertThat(GuiActionRunner.execute(() -> score.song().elementAt(firstNote)
            .getType().isNote()))
            .as("deleting the first note removes the barline left first").isTrue();
    }

    private void setPanelShown(boolean shown) {
        if (shown) {
            panel.showMessagesPanel();
        } else {
            panel.hideMessagesPanel();
        }
    }

    private void toggleWith(Control control) {
        switch (control) {
            case BUTTON -> {
                app.robot().click(messagesButton());
                app.pause();
            }
            case MENU_ITEM -> app.clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
            case SHORTCUT -> app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        }
    }

    private AbstractButton messagesButton() {
        return app.findButtonByName(Actions.TOGGLE_MESSAGES_ACTION.getActionCommand());
    }

    private BufferedImage referenceIcon(ReportStatus status) {
        var host = messagesButton();
        var size = AppDriver.readOnEventThread(() -> host.getIcon().getIconWidth());

        return capture(status.icon(size), host);
    }

    private void assertIcon(ReportStatus expected, String when) {
        var button = messagesButton();
        var icon = AppDriver.readOnEventThread(button::getIcon);

        assertThat(samePixels(capture(icon, button), referenceIcon(expected)))
            .as(when + ": the button shows the status icon").isTrue();
    }

    private void assertControlsFollow(boolean shown, String when) {
        var button = messagesButton();
        var showText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP);
        var hideText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP);

        assertThat(panel.isMessagesPanelVisible()).as(when + ": the panel shows").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(button::isSelected)).as(when + ": the button is selected").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(() -> button.getToolTipText())).as(when + ": the button's tooltip")
            .contains(shown ? hideText : showText)
            .doesNotContain(shown ? showText : hideText);
        assertThat(app.isMenuItemChecked(Actions.TOGGLE_MESSAGES_ACTION)).as(when + ": the menu item is checked")
            .isEqualTo(shown);
    }
}
