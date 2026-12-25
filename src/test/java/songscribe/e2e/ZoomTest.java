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
import java.awt.event.MouseWheelEvent;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ZoomStatusBarPanel;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The zoom of the score: the controls that change it, what they show, and the wheel gesture.
 */
class ZoomTest extends E2ETest {

    private static final ZoomPercent STOP_BELOW_THE_HIGHEST = new ZoomPercent(400);
    private static final ZoomPercent BETWEEN_STOPS = new ZoomPercent(137);

    /** Each rotation goes past a limit from {@link #STOP_BELOW_THE_HIGHEST}. */
    private static final int ROTATION_PAST_THE_HIGHEST = -30;
    private static final int ROTATION_PAST_THE_LOWEST = 19;

    private static final int SMALL_ROTATION_IN = -5;

    private static final ElementLocation NOTE = new ElementLocation(ScoreDriver.THIRD_LINE, 1);

    @Test
    void testEachZoomControlChangesTheScoreAndTheOthersFollow() {
        score.newSong();

        score.zoomTo(ZoomPercent.MAX);
        assertEveryControlShows(ZoomPercent.MAX);
        assertThat(app.isEnabled(Actions.ZOOM_IN_ACTION)).as("Zoom In at the highest zoom").isFalse();

        app.pressShortcut(Actions.ZOOM_OUT_ACTION);
        assertEveryControlShows(STOP_BELOW_THE_HIGHEST);
        assertThat(app.isEnabled(Actions.ZOOM_IN_ACTION)).as("Zoom In below the highest zoom").isTrue();

        openPercentMenu();
        assertThat(checkedStops()).as("the menu checks the zoom of the score")
            .containsExactly(textOf(STOP_BELOW_THE_HIGHEST));
        app.robot().click(menuItemOf(ZoomPercent.MIN));
        app.pause();
        assertEveryControlShows(ZoomPercent.MIN);
        assertThat(app.isEnabled(Actions.ZOOM_OUT_ACTION)).as("Zoom Out at the lowest zoom").isFalse();

        GuiActionRunner.execute(() -> slider().setValue(BETWEEN_STOPS.value()));
        app.pause();
        assertEveryControlShows(BETWEEN_STOPS);
        assertThat(app.isEnabled(Actions.ZOOM_OUT_ACTION)).as("Zoom Out above the lowest zoom").isTrue();
    }

    @Test
    void testAWheelZoomStopsAtTheHighestAndTheLowestZoom() {
        score.loadFixture(SongFixture.MANY_LINES);

        score.zoomTo(STOP_BELOW_THE_HIGHEST);
        zoomByWheelAt(centerOfTheView(), ROTATION_PAST_THE_HIGHEST);
        assertEveryControlShows(ZoomPercent.MAX);

        score.zoomTo(STOP_BELOW_THE_HIGHEST);
        zoomByWheelAt(centerOfTheView(), ROTATION_PAST_THE_LOWEST);
        assertEveryControlShows(ZoomPercent.MIN);
    }

    @Test
    void testAWheelZoomKeepsTheNoteUnderThePointer() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.zoomTo(STOP_BELOW_THE_HIGHEST);
        scrollToTheCenter(NOTE);
        var pointer = score.elementScreenPoint(NOTE);

        zoomByWheelAt(pointer, SMALL_ROTATION_IN);

        assertThat(zoomOfTheScore().value()).as("the wheel zooms in").isGreaterThan(STOP_BELOW_THE_HIGHEST.value());
        assertThat(score.elementBoundsInView(NOTE).contains(inView(pointer)))
            .as("the note is still under the pointer")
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

    /** The one button of the panel that runs no action. */
    private JButton percentButton() {
        return app.robot().finder().find(zoomPanel(), new GenericTypeMatcher<>(JButton.class) {
            @Override
            protected boolean isMatching(JButton button) {
                return button.getAction() == null;
            }
        });
    }

    private ZoomStatusBarPanel zoomPanel() {
        return app.robot().finder().findByType(ZoomStatusBarPanel.class);
    }

    private Point centerOfTheView() {
        return AppDriver.readOnEventThread(() -> {
            var viewport = score.viewport();
            var center = new Point(viewport.getWidth() / 2, viewport.getHeight() / 2);
            SwingUtilities.convertPointToScreen(center, viewport);

            return center;
        });
    }

    private void scrollToTheCenter(ElementLocation location) {
        var bounds = score.elementBoundsInView(location);
        var view = score.viewRect();
        score.scrollViewTo(new Point(
            Math.max(0, (int) bounds.getCenterX() - view.width / 2),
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
                scoreView, MouseWheelEvent.MOUSE_WHEEL, System.currentTimeMillis(), UIUtils.MENU_SHORTCUT_MASK,
                point.x, point.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
        });
        app.pause();
    }
}
