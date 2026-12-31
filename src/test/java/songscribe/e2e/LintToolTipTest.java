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
import java.util.Arrays;
import java.util.function.Predicate;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.lint.LintMark;
import songscribe.ui.ZoomStop;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A lint mark's tooltip, selected in the Messages panel or hovered, shows at the mark's item on the
 * screen. A hover shows the same tooltip on every kind of mark: the heading and the description of
 * the finding, in the look of the theme's tooltips. The placement rule's cases are unit-tested in
 * {@code LintToolTipPlacementTest}.
 */
class LintToolTipTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    private enum Kind {
        REPEAT(LintMark.Flagged.class, MessagesPanelDriver::isRepeatMark),
        MISSING_LYRIC(LintMark.MissingLyric.class, MessagesPanelDriver::isMissingLyricMark),
        ANNOTATION(LintMark.FlaggedAnnotation.class, LintMark.FlaggedAnnotation.class::isInstance);

        private final Class<? extends LintMark> markClass;
        private final Predicate<LintMark> matches;

        Kind(Class<? extends LintMark> markClass, Predicate<LintMark> matches) {
            this.markClass = markClass;
            this.matches = matches;
        }
    }

    @Test
    void testTheKindsCoverEveryLintMark() {
        assertThat(Arrays.stream(Kind.values()).<Class<?>>map(kind -> kind.markClass))
            .containsExactlyInAnyOrder(LintMark.class.getPermittedSubclasses());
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
    void testAHoverShowsTheStandardToolTipOfTheFindingBelowTheItem(Kind kind) {
        load();
        var row = panel.lintRowOf(kind.matches);
        var item = itemOnScreen(row);

        score.enterSelectMode();
        panel.hoverUntilAToolTipShows(centerOf(item));

        assertBelow(item);
        assertThat(panel.showingToolTipText())
            .as("the tooltip has the heading and the description of the finding")
            .isEqualTo(MessagesPanelDriver.toolTipTextOf(panel.findingOfRow(row)));
        panel.assertTheShowingToolTipLooksStandard();
    }

    @Test
    void testAZoomedRowScrollsItsAnnotationClearOfTheViewsRightEdge() {
        load();
        var row = panel.lintRowOf(Kind.ANNOTATION.matches);
        score.zoomTo(ZoomStop.HIGHEST);
        score.scrollViewTo(new Point(0, score.lineBoundsInView(LINE).y));
        assertThat(itemOnScreen(row).getMaxX()).as("the zoom puts the annotation right of the view")
            .isGreaterThan(viewportOnScreen().getMaxX());

        panel.clickRow(row);

        var item = itemOnScreen(row);
        assertThat(item.getMinX()).as("the left edge of the annotation is in the view")
            .isGreaterThanOrEqualTo(viewportOnScreen().getMinX());
        assertThat(item.getMaxX()).as("a space is left right of the annotation")
            .isLessThan(viewportOnScreen().getMaxX());
        assertBelow(item);
    }

    @Test
    void testAHoverNearTheScreensBottomRightShowsTheToolTipAboveAndOnTheScreen() {
        load();
        var row = panel.lintRowOf(Kind.REPEAT.matches);
        var frame = AppDriver.mainFrame();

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
            app.restoreWindow();
        }
    }

    private void load() {
        score.loadFixture(SongFixture.LINT_MARK_OF_EACH_KIND);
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
        return AppDriver.readOnEventThread(() -> new Rectangle(score.viewport().getLocationOnScreen(), score.viewport().getSize()));
    }

    private static Rectangle usableScreen() {
        return AppDriver.readOnEventThread(
            () -> AppDriver.usableScreenBounds(AppDriver.mainFrame().getGraphicsConfiguration()));
    }
}
