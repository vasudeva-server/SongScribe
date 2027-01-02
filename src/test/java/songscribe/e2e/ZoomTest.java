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

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicSliderUI;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.e2e.SongFixture.Place;
import songscribe.layout.ScorePages.Content;
import songscribe.layout.ScorePages.Placement;
import songscribe.ui.UIUtils;
import songscribe.ui.ViewScale;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomStop;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.LyricEditor;
import songscribe.ui.component.ZoomStatusBarPanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The zoom of the score: the controls that change it, what they show, the fit of a page in the window,
 * the wheel gesture, and a zoom while a lyric is edited or a placement waits.
 */
class ZoomTest extends E2ETest {

    private static final ZoomStop STOP_BELOW_THE_HIGHEST = List.of(ZoomStop.values()).reversed().get(1);
    private static final ZoomPercent BETWEEN_STOPS = new ZoomPercent(137);
    private static final int FIRST_PAGE = 0;
    private static final int SECOND_PAGE = 1;
    private static final int THIRDS = 3;

    /** Enough notches to take the zoom from {@link #STOP_BELOW_THE_HIGHEST} to the highest. */
    private static final int ROTATION_IN_TO_THE_HIGHEST = -20;

    /** How far two staff-space positions can be apart through floating-point arithmetic alone. */
    private static final double TOLERANCE_SS = 1e-9;

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testEachZoomControlChangesTheScoreAndTheOthersFollow() {
        score.newSong();

        score.zoomTo(ZoomStop.HIGHEST);
        assertEveryControlShows(ZoomPercent.MAX);
        assertThat(app.isEnabled(AppDriver.actions().zoomInAction)).as("Zoom In at the highest zoom").isFalse();

        app.pressShortcut(AppDriver.actions().zoomOutAction);
        assertEveryControlShows(STOP_BELOW_THE_HIGHEST.getPercent());
        assertThat(app.isEnabled(AppDriver.actions().zoomInAction)).as("Zoom In below the highest zoom").isTrue();

        app.pressKey(KeyStroke.getKeyStroke(
            KeyEvent.VK_EQUALS, UIUtils.MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK));
        assertEveryControlShows(ZoomPercent.MAX);
        app.pressShortcut(AppDriver.actions().zoomOutAction);

        openPercentMenu();
        assertThat(checkedStops()).as("the menu checks the zoom of the score")
            .containsExactly(textOf(STOP_BELOW_THE_HIGHEST.getPercent()));
        app.click(menuItemOf(ZoomPercent.MIN));
        assertEveryControlShows(ZoomPercent.MIN);
        assertThat(app.isEnabled(AppDriver.actions().zoomOutAction)).as("Zoom Out at the lowest zoom").isFalse();

        openPercentMenu();
        app.click(menuItemOf(ZoomPercent.MIN));
        openPercentMenu();
        assertThat(checkedStops()).as("choosing the checked stop again keeps its mark")
            .containsExactly(textOf(ZoomPercent.MIN));
        assertEveryControlShows(ZoomPercent.MIN);
        app.click(menuItemOf(ZoomPercent.MIN));

        dragSliderFromTheLowestZoomToBetweenStops();
        // A drag moves by whole pixels, so it need not reach the percent that it aims at.
        var dragged = new ZoomPercent(AppDriver.readOnEventThread(() -> slider().getValue()));
        assertThat(dragged).as("the drag zooms in").isGreaterThan(ZoomPercent.MIN);
        assertThat(ZoomStop.values()).extracting(ZoomStop::getPercent).as("the drag ends between stops")
            .doesNotContain(dragged);
        assertEveryControlShows(dragged);
        assertThat(app.isEnabled(AppDriver.actions().zoomOutAction)).as("Zoom Out above the lowest zoom").isTrue();

        app.click(zoomInButton());
        var stopAbove = Arrays.stream(ZoomStop.values())
            .map(ZoomStop::getPercent)
            .filter(percent -> percent.compareTo(dragged) > 0)
            .findFirst()
            .orElseThrow();
        assertEveryControlShows(stopAbove);
    }

    @Test
    void testAZoomToItemIsCheckedOnlyAtItsZoomAlsoAfterAClickOnTheCheckedItem() {
        score.newSong();
        var action = AppDriver.actions().zoomStopAction(ZoomStop.PERCENT_200);
        assertThat(app.isMenuItemChecked(action)).as("the mark at 100 percent").isFalse();

        app.clickMenuItem(action);
        assertEveryControlShows(ZoomStop.PERCENT_200.getPercent());
        assertThat(app.isMenuItemChecked(action)).as("the mark after the click").isTrue();

        app.clickMenuItem(action);
        assertEveryControlShows(ZoomStop.PERCENT_200.getPercent());
        assertThat(app.isMenuItemChecked(action)).as("the mark after a second click").isTrue();

        app.pressShortcut(AppDriver.actions().zoomInAction);
        assertThat(app.isMenuItemChecked(action)).as("the mark after Zoom In").isFalse();
    }

    @Test
    void testFitPageInWindowShowsTheWholeCurrentPage() {
        score.loadFixture(SongFixture.TWO_PAGES);
        score.zoomTo(ZoomStop.PERCENT_300);
        scrollToScoreY(ScoreDriver.pageBounds(SECOND_PAGE).y);

        app.pressShortcut(AppDriver.actions().fitPageAction);

        assertPageIsWhollyVisibleAndAsLargeAsTheWindowPermits(SECOND_PAGE);

        score.zoomTo(ZoomStop.PERCENT_300);
        var firstPage = ScoreDriver.pageBounds(FIRST_PAGE);
        // From here, a zoom alone leaves the top of page 1 out of the view, and puts page 2 at its center.
        scrollToScoreY(firstPage.y + firstPage.height * 2 / THIRDS);
        var visible = visibleAreaOfTheScore();
        assertThat(firstPage.contains(visible.getCenterX(), visible.getCenterY()))
            .as("the center of the visible area %s is on page 1 %s", visible, firstPage).isTrue();

        app.pressShortcut(AppDriver.actions().fitPageAction);

        assertPageIsWhollyVisibleAndAsLargeAsTheWindowPermits(FIRST_PAGE);
    }

    @Test
    void testFitPageInWindowShowsTheGapAboveAPageThatIsTooHighAtTheLowestZoom() {
        score.loadFixture(SongFixture.TWO_PAGES);

        try {
            app.lowerWindowToItsMinimumHeight();
            score.zoomTo(ZoomStop.PERCENT_300);
            scrollToScoreY(ScoreDriver.pageBounds(SECOND_PAGE).y);

            app.pressShortcut(AppDriver.actions().fitPageAction);

            assertEveryControlShows(ZoomPercent.MIN);
            var visible = visibleAreaOfTheScore();
            assertThat(ScoreDriver.pageBounds(SECOND_PAGE).height).as("page 2 is higher than the view")
                .isGreaterThan(visible.height);
            var firstPage = ScoreDriver.pageBounds(FIRST_PAGE);
            assertThat(visible.y).as("the view starts at the top of the gap above page 2")
                .isEqualTo(firstPage.y + firstPage.height);
        } finally {
            app.restoreWindow();
        }
    }

    @Test
    void testANewDocumentStartsAtTheNaturalZoom() {
        score.newSong();
        score.zoomTo(ZoomStop.HIGHEST);
        assertThat(zoomOfTheScore()).as("the zoom before the new document").isEqualTo(ZoomPercent.MAX);

        score.newSong();

        assertEveryControlShows(ZoomPercent.NATURAL);
    }

    @Test
    void testAWheelZoomKeepsTheNoteUnderThePointer() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.zoomTo(STOP_BELOW_THE_HIGHEST);
        var note = SongFixture.MANY_LINES.at(Place.SECOND_NOTE_OF_THIRD_LINE);
        score.scrollToAQuarterOfTheViewWidth(note);
        var pointer = score.elementScreenPoint(note);

        var view = score.viewRect();
        var bounds = score.elementBoundsInView(note);
        assertThat(view.contains(bounds)).as("the note %s is wholly in the view %s", bounds, view).isTrue();
        // A zoom by f about the view's center moves the note's center from d to f * d away from it, and
        // widens the note to f * width, so the note leaves the unmoved pointer only when
        // (f - 1) * d > f * width / 2.
        var zoomFactor = ZoomPercent.MAX.ratioTo(STOP_BELOW_THE_HIGHEST.getPercent());
        assertThat(Math.abs(view.getCenterX() - bounds.getCenterX()))
            .as("after a zoom at the center of the view %s, the pointer is not on the note %s", view, bounds)
            .isGreaterThan(zoomFactor * bounds.width / (2 * (zoomFactor - 1)));

        zoomByWheelAt(pointer, ROTATION_IN_TO_THE_HIGHEST);

        assertThat(zoomOfTheScore()).as("the wheel zooms in").isEqualTo(ZoomPercent.MAX);
        var zoomedBounds = score.elementBoundsInView(note);
        var pointerInView = inView(pointer);
        assertThat(zoomedBounds.contains(pointerInView))
            .as("the note %s is still under the pointer %s", zoomedBounds, pointerInView)
            .isTrue();
    }

    @Test
    void testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var note = fixture.at(Place.FIRST_NOTE);
        lyrics.openLyricEditorOn(note);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        var editor = AppDriver.readOnEventThread(lyrics::activeEditor);
        assertThat(app.isEnabled(AppDriver.actions().zoomInAction)).as("Zoom In while a lyric is edited").isTrue();

        lyrics.pressEditorShortcut(AppDriver.actions().zoomInAction);

        assertThat(zoomOfTheScore()).as("the shortcut zooms in").isGreaterThan(ZoomPercent.NATURAL);
        assertThat(AppDriver.readOnEventThread(lyrics::activeEditor)).as("the same editor is open").isSameAs(editor);
        lyrics.assertEditorOn(note, "the editor stays on its note");
        var text = AppDriver.readOnEventThread(editor::getText);
        assertThat(text).as("the typed text").isEqualTo(LyricEditorDriver.SYLLABLE);
        var editorBounds = AppDriver.readOnEventThread(() -> SwingUtilities.convertRectangle(
            editor.getParent(), editor.getBounds(), score.viewport().getView()));
        assertThat(score.elementBoundsInView(note).getCenterX()).as("the center of the note, under which the editor is")
            .isBetween(editorBounds.getMinX(), editorBounds.getMaxX());

        // The key of this shortcut is the one that ends a syllable with a hyphen.
        var zoomedIn = zoomOfTheScore();
        lyrics.pressEditorShortcut(AppDriver.actions().zoomOutAction);

        assertThat(zoomOfTheScore()).as("the shortcut zooms out").isLessThan(zoomedIn);
        assertThat(AppDriver.readOnEventThread(lyrics::activeEditor)).as("the same editor is open").isSameAs(editor);
        var textAfterZoomOut = AppDriver.readOnEventThread(editor::getText);
        assertThat(textAfterZoomOut).as("the typed text").isEqualTo(LyricEditorDriver.SYLLABLE);

        var beforeButton = zoomOfTheScore();
        app.click(zoomInButton());

        assertThat(zoomOfTheScore()).as("the button zooms in").isGreaterThan(beforeButton);
        assertTheEditGoesOn(editor, "after the Zoom In button");

        openPercentMenu();
        app.click(menuItemOf(ZoomPercent.MIN));

        assertThat(zoomOfTheScore()).as("the percent menu zooms").isEqualTo(ZoomPercent.MIN);
        assertTheEditGoesOn(editor, "after the percent menu");

        dragSliderFromTheLowestZoomToBetweenStops();

        assertThat(zoomOfTheScore()).as("the slider zooms").isGreaterThan(ZoomPercent.MIN);
        assertTheEditGoesOn(editor, "after the slider");

        lyrics.closeEditor();
    }

    @Test
    void testAZoomWhileAPlacementWaitsKeepsItWaiting() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));

        try {
            score.startPaste();

            app.click(zoomInButton());
            assertThat(zoomOfTheScore()).as("the button zooms in").isGreaterThan(ZoomPercent.NATURAL);
            assertThat(score.isPlacementPending()).as("the paste waits after the button").isTrue();

            score.zoomTo(ZoomStop.PERCENT_300);
            assertThat(zoomOfTheScore()).as("the shortcut zooms").isEqualTo(ZoomStop.PERCENT_300.getPercent());
            assertThat(score.isPlacementPending()).as("the paste waits after the shortcut").isTrue();
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testTheBoundsOfTwoLinesNeverOverlapAtAnyZoomStop() {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);
        var lines = AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getMainPanel().pages().lines());
        var lineCount = lines.size();
        assertThat(lines).as("the lines are on one page").allMatch(line -> line.pageIndex() == 0);

        // With a gap between the paint extents of two lines, their bounds could not overlap anyway.
        for (var i = 1; i < lineCount; i++) {
            var upper = lines.get(i - 1);
            assertThat(lines.get(i).top().value()).as("the top of line %d is the bottom of the line before it", i)
                .isCloseTo(upper.top().value() + upper.height().value(), within(TOLERANCE_SS));
        }

        var isCutNeededAtAnyStop = false;

        for (var stop : ZoomStop.values()) {
            openPercentMenu();
            app.click(menuItemOf(stop.getPercent()));
            assertThat(zoomOfTheScore()).as("the percent menu zooms").isEqualTo(stop.getPercent());

            for (var i = 1; i < lineCount; i++) {
                var upper = score.lineBoundsInView(i - 1);
                var lower = score.lineBoundsInView(i);
                assertThat(upper.y + upper.height)
                    .as("the bottom of line %d is not below the top of line %d at %s", i - 1, i, stop)
                    .isLessThanOrEqualTo(lower.y);
                isCutNeededAtAnyStop |= isRoundedLineIntoTheNext(lines.get(i - 1), lines.get(i));
            }
        }

        assertThat(isCutNeededAtAnyStop).as("at some stop, the rounding puts a line into the next one").isTrue();
    }

    /**
     * Whether, at the zoom of the score, the height of the upper line rounded up to a whole pixel is
     * more than the distance from its top to the top of the lower line. Both are on the same page.
     */
    private static boolean isRoundedLineIntoTheNext(
        Placement<Content.StaffLine> upper, Placement<Content.StaffLine> lower
    ) {
        return AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();
            var pageStack = scoreView.getMainPanel().shownPageStack();
            var distance = pageStack.contentY(lower.pageIndex(), lower.top())
                - pageStack.contentY(upper.pageIndex(), upper.top());

            return scoreView.getViewScale().toViewPx(upper.height()).sizePx() > distance;
        });
    }

    /** The view goes to the left edge of the score. */
    private void scrollToScoreY(int scoreY) {
        var y = AppDriver.readOnEventThread(() -> SwingUtilities.convertPoint(
            ScoreDriver.scoreView(), 0, scoreY, score.viewport().getView()).y);
        score.scrollViewTo(new Point(0, y));
    }

    /** In the coordinates of the score view, as {@link ScoreDriver#pageBounds} is. */
    private Rectangle visibleAreaOfTheScore() {
        return AppDriver.readOnEventThread(() -> SwingUtilities.convertRectangle(
            score.viewport().getView(), score.viewport().getViewRect(), ScoreDriver.scoreView()));
    }

    private void assertPageIsWhollyVisibleAndAsLargeAsTheWindowPermits(int pageIndex) {
        var visible = visibleAreaOfTheScore();
        var page = ScoreDriver.pageBounds(pageIndex);
        assertThat(visible.contains(page))
            .as("the visible area %s holds page %d %s", visible, pageIndex + 1, page).isTrue();

        var percent = zoomOfTheScore();
        assertEveryControlShows(percent);

        var view = score.viewRect();
        var largerPage = paddedPageSizeAt(new ZoomPercent(percent.value() + 1));
        assertThat(largerPage.width > view.width || largerPage.height > view.height)
            .as("at one percent more than %s, page %d with its padding %s does not fit in the view %s",
                percent, pageIndex + 1, largerPage, view)
            .isTrue();

        var spaceAbove = page.y - visible.y;
        var spaceBelow = visible.y + visible.height - (page.y + page.height);
        var panelHeight = AppDriver.readOnEventThread(() -> score.viewport().getView().getHeight());
        var isHeldByTheTopEdge = spaceAbove < spaceBelow && view.y == 0;
        var isHeldByTheBottomEdge = spaceBelow < spaceAbove && view.y + view.height == panelHeight;
        assertThat(Math.abs(spaceAbove - spaceBelow) <= 1 || isHeldByTheTopEdge || isHeldByTheBottomEdge)
            .as("the space above page %d, %d, and below it, %d, are equal as far as the edges permit, with the view %s "
                + "in a panel %d high", pageIndex + 1, spaceAbove, spaceBelow, view, panelHeight)
            .isTrue();
    }

    private static Dimension paddedPageSizeAt(ZoomPercent percent) {
        return AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();
            var panelSize = scoreView.getScrollPane().getViewport().getView().getPreferredSize();
            var scoreSize = scoreView.getPreferredSize();
            var paper = scoreView.getMainPanel().shownPageStack().geometry().paper();
            var viewScale = ViewScale.at(percent);

            return new Dimension(
                viewScale.toViewPx(paper.width()).sizePx() + panelSize.width - scoreSize.width,
                viewScale.toViewPx(paper.height()).sizePx() + panelSize.height - scoreSize.height);
        });
    }

    private void assertEveryControlShows(ZoomPercent percent) {
        assertThat(zoomOfTheScore()).as("the zoom of the score").isEqualTo(percent);
        assertThat(AppDriver.readOnEventThread(() -> percentButton().getText())).as("the percent in the status bar")
            .startsWith(textOf(percent));
        assertThat(AppDriver.readOnEventThread(() -> slider().getValue())).as("the slider").isEqualTo(percent.value());
    }

    private void assertTheEditGoesOn(LyricEditor editor, String when) {
        assertThat(AppDriver.readOnEventThread(lyrics::activeEditor)).as("the same editor is open " + when)
            .isSameAs(editor);
        var text = AppDriver.readOnEventThread(editor::getText);
        assertThat(text).as("the typed text " + when).isEqualTo(LyricEditorDriver.SYLLABLE);
        assertThat(AppDriver.readOnEventThread(editor::isFocusOwner)).as("the editor has the focus " + when)
            .isTrue();
    }

    private ZoomPercent zoomOfTheScore() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getViewScale().getZoomPercent());
    }

    private static String textOf(ZoomPercent percent) {
        return Strings.STATUS_ZOOM_PERCENT.format(percent.value());
    }

    private void openPercentMenu() {
        app.openPopup(percentButton(), textOf(ZoomPercent.MIN), JCheckBoxMenuItem.class::isInstance);
    }

    private JCheckBoxMenuItem menuItemOf(ZoomPercent percent) {
        return app.showingComponentsOf(JCheckBoxMenuItem.class).stream()
            .filter(item -> textOf(percent).equals(item.getText()))
            .findFirst()
            .orElseThrow();
    }

    private List<String> checkedStops() {
        return app.showingComponentsOf(JCheckBoxMenuItem.class).stream()
            .filter(AbstractButton::isSelected)
            .map(AbstractButton::getText)
            .toList();
    }

    private JSlider slider() {
        return app.robot().finder().findByType(zoomPanel(), JSlider.class);
    }

    /**
     * The screen point of the slider where the thumb shows {@code percent}: the rightmost one that
     * the slider reads as no more than it, which is on the thumb also at the left end of the track.
     */
    private Point sliderPointOf(ZoomPercent percent) {
        return AppDriver.readOnEventThread(() -> {
            var slider = slider();
            var sliderUI = (BasicSliderUI) slider.getUI();
            var x = IntStream.range(0, slider.getWidth())
                .filter(candidate -> sliderUI.valueForXPosition(candidate) <= percent.value())
                .max()
                .orElseThrow();
            var point = new Point(x, slider.getHeight() / 2);
            SwingUtilities.convertPointToScreen(point, slider);

            return point;
        });
    }

    /** The score is at the lowest zoom when this is called. */
    private void dragSliderFromTheLowestZoomToBetweenStops() {
        app.drag(sliderPointOf(ZoomPercent.MIN), sliderPointOf(BETWEEN_STOPS));
    }

    private JButton zoomInButton() {
        return app.robot().finder().find(zoomPanel(), new GenericTypeMatcher<>(JButton.class) {
            @Override
            protected boolean isMatching(JButton button) {
                return button.getAction() == AppDriver.actions().zoomInAction;
            }
        });
    }

    private JButton percentButton() {
        return app.robot().finder().findByName(zoomPanel(), ComponentNames.ZOOM_PERCENT_BUTTON, JButton.class);
    }

    private ZoomStatusBarPanel zoomPanel() {
        return app.robot().finder().findByType(ZoomStatusBarPanel.class);
    }

    private Point inView(Point screenPoint) {
        return AppDriver.readOnEventThread(() -> {
            var point = new Point(screenPoint);
            SwingUtilities.convertPointFromScreen(point, score.viewport().getView());

            return point;
        });
    }

    /**
     * Holds the menu shortcut key (Command on macOS). The event is synthetic, because the robot does
     * not reliably carry keyboard modifiers.
     */
    private void zoomByWheelAt(Point screenPoint, int rotation) {
        GuiActionRunner.execute(() -> {
            var scoreView = ScoreDriver.scoreView();
            var point = new Point(screenPoint);
            SwingUtilities.convertPointFromScreen(point, scoreView);
            scoreView.dispatchEvent(new MouseWheelEvent(
                scoreView, MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(), UIUtils.MENU_SHORTCUT_MASK,
                point.x, point.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
        });
        app.pause();
    }
}
