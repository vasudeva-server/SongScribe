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
import java.awt.Toolkit;
import java.util.Comparator;
import java.util.Objects;
import java.util.function.Predicate;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.lint.LintMark;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ZoomLevelAction;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A lint mark's tooltip, selected in the Messages panel or hovered, shows at the mark's item on the
 * screen. The placement rule's cases are unit-tested in {@code LintToolTipPlacementTest}.
 */
class LintToolTipPositionTest extends E2ETest {

    /** A note with no lyric, a left repeat with no right repeat, and a note annotated "D.C. al Fine". */
    private static final String EACH_KIND_FIXTURE = "lint-mark-of-each-kind";

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    private enum Kind {
        REPEAT(MessagesPanelDriver::isRepeatMark),
        MISSING_LYRIC(MessagesPanelDriver::isMissingLyricMark),
        ANNOTATION(mark -> mark instanceof LintMark.FlaggedAnnotation);

        private final Predicate<LintMark> matches;

        Kind(Predicate<LintMark> matches) {
            this.matches = matches;
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Kind.class)
    void testASelectedRowShowsItsToolTipBelowTheItem(Kind kind) {
        load();
        var row = panel.lintRowOf(kind.matches);

        panel.clickRow(row);

        assertBelow(itemOnScreen(row));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Kind.class)
    void testAHoverShowsTheToolTipBelowTheItem(Kind kind) {
        load();
        var item = itemOnScreen(panel.lintRowOf(kind.matches));

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(centerOf(item));

        assertBelow(item);
    }

    @Test
    void testAZoomedRowScrollsItsAnnotationClearOfTheViewsRightEdge() {
        load();
        var row = panel.lintRowOf(Kind.ANNOTATION.matches);
        var highestZoom = Actions.ZOOM_LEVEL_ACTIONS.stream()
            .max(Comparator.comparingInt(ZoomLevelAction::getZoomPercent))
            .orElseThrow();
        app.pressShortcut(highestZoom);
        score.performLayout(LINE);
        score.scrollViewTo(new Point(0, score.lineBoundsInView(LINE).y));
        assertThat(itemOnScreen(row).getMaxX()).as("the zoom puts the annotation right of the view")
            .isGreaterThan(viewportOnScreen().getMaxX());

        panel.clickRow(row);

        var item = itemOnScreen(row);
        assertThat(item.getMaxX()).as("a space is left right of the annotation")
            .isLessThan(viewportOnScreen().getMaxX());
        assertBelow(item);
    }

    @Test
    void testAHoverNearTheScreensBottomRightShowsTheToolTipAboveAndOnTheScreen() {
        load();
        var row = panel.lintRowOf(Kind.REPEAT.matches);
        var frame = MainFrame.getInstance();
        var originalBounds = Objects.requireNonNull(GuiActionRunner.execute(() -> frame.getBounds()));

        try {
            var usable = usableScreen();
            var item = itemOnScreen(row);
            GuiActionRunner.execute(() -> frame.setLocation(
                frame.getX() + (int) usable.getMaxX() - (int) item.getMaxX(),
                frame.getY() + (int) usable.getMaxY() - (int) item.getMaxY()));
            app.pause();

            var moved = itemOnScreen(row);
            score.enterSelectMode();
            panel.hoverUntilAToolTipShows(centerOf(moved));

            var toolTip = panel.showingToolTipBoundsOnScreen();
            assertThat(toolTip.getMaxY()).as("the tooltip is above the item").isEqualTo(moved.getMinY());
            assertThat(toolTip.getMaxX()).as("the tooltip is pushed onto the screen").isEqualTo(usable.getMaxX());
        } finally {
            GuiActionRunner.execute(() -> frame.setBounds(originalBounds));
        }
    }

    private void load() {
        score.loadFixture(EACH_KIND_FIXTURE);
        panel.showMessagesPanel();
    }

    private Rectangle itemOnScreen(int row) {
        return panel.markBoundsOnScreen(LINE, panel.findingOfRow(row).mark());
    }

    private void assertBelow(Rectangle item) {
        assertThat(panel.showingToolTipBoundsOnScreen().getLocation())
            .as("the tooltip is below the item, on its left edge")
            .isEqualTo(new Point(item.x, item.y + item.height));
    }

    private static Point centerOf(Rectangle bounds) {
        return new Point((int) bounds.getCenterX(), (int) bounds.getCenterY());
    }

    private Rectangle viewportOnScreen() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new Rectangle(score.viewport().getLocationOnScreen(), score.viewport().getSize())));
    }

    private static Rectangle usableScreen() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var configuration = MainFrame.getInstance().getGraphicsConfiguration();
            var bounds = configuration.getBounds();
            var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);

            return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
                bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
        }));
    }
}
