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
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JListFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.dom.AttachmentKind;
import songscribe.lint.LintFinding;
import songscribe.lint.LintMark;
import songscribe.report.ReportRow;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ReportPanel;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the Messages panel, and reads it as a user sees it: the rows of its report list, the
 * selected row, and the lint tooltip that the score shows.
 * <p>
 * A change row and a lint row look alike through public API, so a row is told apart by its index:
 * the change rows come first, then one lint row per finding of the song's lint report, in the
 * report's order.
 */
final class MessagesPanelDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    MessagesPanelDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    /**
     * How much longer than the tooltip manager's initial delay a test waits for a hover tooltip,
     * for the robot's pointer motion and the event queue.
     */
    private static final int HOVER_TOOLTIP_MARGIN_MS = 5_000;

    void showMessagesPanel() {
        if (!isMessagesPanelVisible()) {
            app.clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel shows").isTrue();
    }

    void hideMessagesPanel() {
        if (isMessagesPanelVisible()) {
            app.clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel is hidden").isFalse();
    }

    static boolean isMessagesPanelVisible() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> MainFrame.getInstance().isMessagesPanelVisible()));
    }

    JList<?> reportList() {
        @SuppressWarnings("unchecked")
        var listType = (Class<JList<?>>) (Class<?>) JList.class;

        return app.robot().finder().find(new GenericTypeMatcher<>(listType) {
            @Override
            protected boolean isMatching(JList<?> candidate) {
                return SwingUtilities.getAncestorOfClass(ReportPanel.class, candidate) != null;
            }
        });
    }

    int rowCount() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> list.getModel().getSize()));
    }

    int[] selectedRows() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(list::getSelectedIndices));
    }

    /** Clicks the row with the robot, which leaves the pointer on the row. */
    void clickRow(int index) {
        new JListFixture(app.robot(), reportList()).clickItem(index);
        app.pause();
    }

    Point rowScreenPoint(int index) {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var cell = Objects.requireNonNull(list.getCellBounds(index, index));
            var location = list.getLocationOnScreen();

            return new Point(location.x + (int) cell.getCenterX(), location.y + (int) cell.getCenterY());
        }));
    }

    /** Moves the pointer out of the list onto the panel's header, where nothing shows a tooltip. */
    void movePointerOutOfTheList() {
        var list = reportList();
        var point = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var scrollPane = SwingUtilities.getAncestorOfClass(JScrollPane.class, list);
            var location = scrollPane.getLocationOnScreen();

            return new Point(location.x + scrollPane.getWidth() / 2, location.y - 1);
        }));

        app.robot().moveMouse(point);
        app.pause();
    }

    List<LintFinding> findings() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> score.scoreView().getLintReport().findings()));
    }

    /** The number of change rows, which come before the lint rows. */
    int changeRowCount() {
        return rowCount() - findings().size();
    }

    /** The change rows, as the user reads them. */
    List<ReportRow.ChangeRow> changeRows() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var model = list.getModel();

            return IntStream.range(0, model.getSize())
                .mapToObj(model::getElementAt)
                .filter(ReportRow.ChangeRow.class::isInstance)
                .map(ReportRow.ChangeRow.class::cast)
                .toList();
        }));
    }

    /** The index of the lint row of the first finding whose mark {@code matches} accepts. */
    int lintRowOf(Predicate<LintMark> matches) {
        var all = findings();

        for (var i = 0; i < all.size(); i++) {
            if (matches.test(all.get(i).mark())) {
                return changeRowCount() + i;
            }
        }

        throw new AssertionError("no finding has the mark");
    }

    /** The finding that the lint row at {@code row} shows. */
    LintFinding findingOfRow(int row) {
        return findings().get(row - changeRowCount());
    }

    static boolean isRepeatMark(LintMark mark) {
        return mark instanceof LintMark.Flagged && mark.element().getType().isRepeat();
    }

    static boolean isMissingLyricMark(LintMark mark) {
        return mark instanceof LintMark.MissingLyric;
    }

    /** The text of the tooltip of a mark that only {@code finding} marks. */
    static String toolTipTextOf(LintFinding finding) {
        return UIUtils.toolTipHtml(List.of(new UIUtils.ToolTipSection(finding.heading().text(), null, finding.description())));
    }

    Collection<JToolTip> showingToolTips() {
        return app.robot().finder().findAll(new GenericTypeMatcher<>(JToolTip.class, true) {
            @Override
            protected boolean isMatching(JToolTip candidate) {
                return true;
            }
        });
    }

    /** The text of the one tooltip that shows. */
    String showingToolTipText() {
        var toolTips = showingToolTips();
        assertThat(toolTips).as("one tooltip shows").hasSize(1);
        var toolTip = toolTips.iterator().next();

        return Objects.requireNonNull(GuiActionRunner.execute(toolTip::getTipText));
    }

    void assertNoToolTipShows(String when) {
        app.robot().waitForIdle();
        assertThat(showingToolTips()).as(when + ": no tooltip shows").isEmpty();
    }

    void assertNoRowSelectedAndNoToolTip(String when) {
        assertThat(selectedRows()).as(when + ": no row is selected").isEmpty();
        assertNoToolTipShows(when);
    }

    /**
     * Rests the pointer on {@code screenPoint} and waits for the tooltip manager to show a
     * tooltip there. The manager's delays are left as they are.
     */
    void hoverUntilAToolTipShows(Point screenPoint) {
        app.robot().moveMouse(screenPoint);

        var timeoutMs = ToolTipManager.sharedInstance().getInitialDelay() + HOVER_TOOLTIP_MARGIN_MS;
        Pause.pause(new Condition("a hover tooltip shows") {
            @Override
            public boolean test() {
                return !showingToolTips().isEmpty();
            }
        }, Timeout.timeout(timeoutMs));
    }

    /** The bounds on the screen of the item that a mark is drawn on. */
    Rectangle markBoundsOnScreen(int lineIndex, LintMark mark) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var rectSs = switch (mark) {
                case LintMark.Flagged flagged -> layoutResult.elementHitRectSs(flagged.element());
                case LintMark.FlaggedAnnotation annotation -> Objects.requireNonNull(
                    layoutResult.decorationLayouts().getDecorationLayout(Objects.requireNonNull(
                        annotation.element().findAttachment(AttachmentKind.ANNOTATION)))).inkRectSs();
                case LintMark.MissingLyric missing -> layoutResult.lyricBoxRectSs(
                    Objects.requireNonNull(layoutResult.getLyricPlaceholder(missing.element())));
            };
            var bounds = score.layoutRectInLine(lineComponent, rectSs);
            var origin = lineComponent.getLocationOnScreen();
            bounds.translate(origin.x, origin.y);

            return bounds;
        }));
    }

    /** The bounds on the screen of the one tooltip that shows. */
    Rectangle showingToolTipBoundsOnScreen() {
        var toolTips = showingToolTips();
        assertThat(toolTips).as("one tooltip shows").hasSize(1);
        var toolTip = toolTips.iterator().next();

        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new Rectangle(toolTip.getLocationOnScreen(), toolTip.getSize())));
    }

    /** The screen point at the center of the "?" that marks the missing lyric of an element. */
    Point missingLyricScreenPoint(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var placeholder = layoutResult.getLyricPlaceholder(lineComponent.getLine().getElement(elementIndex));
            assertThat(placeholder).as("a \"?\" marks the missing lyric").isNotNull();

            return score.layoutCenterOnScreen(lineComponent, layoutResult.lyricBoxRectSs(placeholder));
        }));
    }
}
