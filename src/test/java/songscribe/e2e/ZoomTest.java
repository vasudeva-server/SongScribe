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
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicSliderUI;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.ZoomStatusBarPanel;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The zoom of the score: the controls that change it, what they show, and the wheel gesture.
 */
class ZoomTest extends E2ETest {

    private static final ZoomStop STOP_BELOW_THE_HIGHEST = List.of(ZoomStop.values()).reversed().get(1);
    private static final ZoomPercent BETWEEN_STOPS = new ZoomPercent(137);

    /** Enough notches to take the zoom from {@link #STOP_BELOW_THE_HIGHEST} to the highest. */
    private static final int ROTATION_IN_TO_THE_HIGHEST = -20;

    private static final int VIEW_WIDTHS_PER_NOTE_OFFSET = 4;

    @Test
    void testEachZoomControlChangesTheScoreAndTheOthersFollow() {
        score.newSong();

        score.zoomTo(ZoomStop.HIGHEST);
        assertEveryControlShows(ZoomPercent.MAX);
        assertThat(app.isEnabled(Actions.ZOOM_IN_ACTION)).as("Zoom In at the highest zoom").isFalse();

        app.pressShortcut(Actions.ZOOM_OUT_ACTION);
        assertEveryControlShows(STOP_BELOW_THE_HIGHEST.getPercent());
        assertThat(app.isEnabled(Actions.ZOOM_IN_ACTION)).as("Zoom In below the highest zoom").isTrue();

        openPercentMenu();
        assertThat(checkedStops()).as("the menu checks the zoom of the score")
            .containsExactly(textOf(STOP_BELOW_THE_HIGHEST.getPercent()));
        app.robot().click(menuItemOf(ZoomPercent.MIN));
        app.pause();
        assertEveryControlShows(ZoomPercent.MIN);
        assertThat(app.isEnabled(Actions.ZOOM_OUT_ACTION)).as("Zoom Out at the lowest zoom").isFalse();

        openPercentMenu();
        app.robot().click(menuItemOf(ZoomPercent.MIN));
        app.pause();
        openPercentMenu();
        assertThat(checkedStops()).as("choosing the checked stop again keeps its mark")
            .containsExactly(textOf(ZoomPercent.MIN));
        assertEveryControlShows(ZoomPercent.MIN);
        app.robot().click(menuItemOf(ZoomPercent.MIN));
        app.pause();

        app.drag(sliderPointOf(ZoomPercent.MIN), sliderPointOf(BETWEEN_STOPS));
        // A drag moves by whole pixels, so it need not reach the percent that it aims at.
        var dragged = new ZoomPercent(AppDriver.readOnEventThread(() -> slider().getValue()));
        assertThat(dragged).as("the drag zooms in").isGreaterThan(ZoomPercent.MIN);
        assertThat(ZoomStop.values()).extracting(ZoomStop::getPercent).as("the drag ends between stops")
            .doesNotContain(dragged);
        assertEveryControlShows(dragged);
        assertThat(app.isEnabled(Actions.ZOOM_OUT_ACTION)).as("Zoom Out above the lowest zoom").isTrue();

        app.robot().click(zoomInButton());
        app.pause();
        var stopAbove = Arrays.stream(ZoomStop.values())
            .map(ZoomStop::getPercent)
            .filter(percent -> percent.compareTo(dragged) > 0)
            .findFirst()
            .orElseThrow();
        assertEveryControlShows(stopAbove);
    }

    @Test
    void testAWheelZoomKeepsTheNoteUnderThePointer() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.zoomTo(STOP_BELOW_THE_HIGHEST);
        var note = SongFixture.MANY_LINES.at(SongFixture.Place.SECOND_NOTE_OF_THIRD_LINE);
        scrollToAQuarterOfTheViewWidth(note);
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

    private void assertEveryControlShows(ZoomPercent percent) {
        assertThat(zoomOfTheScore()).as("the zoom of the score").isEqualTo(percent);
        assertThat(AppDriver.readOnEventThread(() -> percentButton().getText())).as("the percent in the status bar")
            .startsWith(textOf(percent));
        assertThat(AppDriver.readOnEventThread(() -> slider().getValue())).as("the slider").isEqualTo(percent.value());
    }

    private ZoomPercent zoomOfTheScore() {
        return AppDriver.readOnEventThread(() -> score.scoreView().getViewScale().getZoomPercent());
    }

    private static String textOf(ZoomPercent percent) {
        return Strings.get(Strings.STATUS_ZOOM_PERCENT, percent.value());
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

    private JButton zoomInButton() {
        return app.robot().finder().find(zoomPanel(), new GenericTypeMatcher<>(JButton.class) {
            @Override
            protected boolean isMatching(JButton button) {
                return button.getAction() == Actions.ZOOM_IN_ACTION;
            }
        });
    }

    private JButton percentButton() {
        return app.robot().finder().findByName(zoomPanel(), ComponentNames.ZOOM_PERCENT_BUTTON, JButton.class);
    }

    private ZoomStatusBarPanel zoomPanel() {
        return app.robot().finder().findByType(ZoomStatusBarPanel.class);
    }

    /** Vertically, the element goes to the center of the view. */
    private void scrollToAQuarterOfTheViewWidth(ElementLocation location) {
        var bounds = score.elementBoundsInView(location);
        var view = score.viewRect();
        score.scrollViewTo(new Point(
            Math.max(0, (int) bounds.getCenterX() - view.width / VIEW_WIDTHS_PER_NOTE_OFFSET),
            Math.max(0, (int) bounds.getCenterY() - view.height / 2)));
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
            var scoreView = score.scoreView();
            var point = new Point(screenPoint);
            SwingUtilities.convertPointFromScreen(point, scoreView);
            scoreView.dispatchEvent(new MouseWheelEvent(
                scoreView, MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(), UIUtils.MENU_SHORTCUT_MASK,
                point.x, point.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
        });
        app.pause();
    }
}
