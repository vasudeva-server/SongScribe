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
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.fixture.JListFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.layout.LintMarkGeometry;
import songscribe.lint.LintFinding;
import songscribe.lint.LintMark;
import songscribe.report.ReportRow;
import songscribe.ui.ToolTip;
import songscribe.ui.component.ReportPanel;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.NullGuards.assertNonNull;

/**
 * Drives the Messages panel, and reads it as a user sees it: the rows of its report list, the
 * selected row, and the lint tooltip that the score shows.
 * <p>
 * Call a method that answers a live window component or song object on the event thread, as
 * {@link AppDriver} states. Every other method moves to that thread itself.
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
            app.clickMenuItem(AppDriver.actions().toggleMessagesAction);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel shows").isTrue();
    }

    void hideMessagesPanel() {
        if (isMessagesPanelVisible()) {
            app.clickMenuItem(AppDriver.actions().toggleMessagesAction);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel is hidden").isFalse();
    }

    /** The panel must show. */
    void clickHideButton() {
        var list = reportList();
        var hideTooltip = Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP.get();
        var button = AppDriver.readOnEventThread(() -> app.robot().finder().find(
            SwingUtilities.getAncestorOfClass(ReportPanel.class, list),
            new GenericTypeMatcher<>(JButton.class) {
                @Override
                protected boolean isMatching(JButton candidate) {
                    return hideTooltip.equals(candidate.getToolTipText());
                }
            }));

        app.click(button);
    }

    boolean isMessagesPanelVisible() {
        return AppDriver.readOnEventThread(() -> AppDriver.mainFrame().getMessagesSplit().isMessagesPanelVisible());
    }

    int panelWidth() {
        var list = reportList();

        return AppDriver.readOnEventThread(
            () -> SwingUtilities.getAncestorOfClass(ReportPanel.class, list).getWidth());
    }

    /** The panel must show. */
    void widenPanelWithDividerBy(int distancePx) {
        var list = reportList();
        var from = AppDriver.readOnEventThread(() -> {
            // A theme change replaces the divider, so each drag looks it up again.
            var splitPane = (JSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, list);
            var divider = ((BasicSplitPaneUI) splitPane.getUI()).getDivider();
            var location = divider.getLocationOnScreen();

            return new Point(location.x + divider.getWidth() / 2, location.y + divider.getHeight() / 2);
        });

        app.drag(from, new Point(from.x - distancePx, from.y));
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

        return AppDriver.readOnEventThread(() -> list.getModel().getSize());
    }

    int[] selectedRows() {
        var list = reportList();

        return AppDriver.readOnEventThread(list::getSelectedIndices);
    }

    /** The pointer stays on the row. */
    void clickRow(int index) {
        new JListFixture(app.robot(), reportList()).clickItem(index);
        app.pause();
    }

    Point rowScreenPoint(int index) {
        var list = reportList();

        return AppDriver.readOnEventThread(() -> {
            var cell = assertNonNull(list.getCellBounds(index, index));
            var location = list.getLocationOnScreen();

            return new Point(location.x + (int) cell.getCenterX(), location.y + (int) cell.getCenterY());
        });
    }

    /** The pointer ends on the panel's header, where nothing shows a tooltip. */
    void movePointerOutOfTheList() {
        var list = reportList();
        var point = AppDriver.readOnEventThread(() -> {
            var scrollPane = SwingUtilities.getAncestorOfClass(JScrollPane.class, list);
            var location = scrollPane.getLocationOnScreen();

            return new Point(location.x + scrollPane.getWidth() / 2, location.y - 1);
        });

        app.robot().moveMouse(point);
        app.pause();
    }

    List<LintFinding> findings() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getLintReport().findings());
    }

    private List<ReportRow> rows() {
        var list = reportList();

        return AppDriver.readOnEventThread(() -> {
            var model = list.getModel();

            return IntStream.range(0, model.getSize())
                .mapToObj(i -> (ReportRow) model.getElementAt(i))
                .toList();
        });
    }

    /**
     * @return the texts the panel draws in the cell of the row at {@code index}, from top to
     *         bottom: the heading, the place when the row has one, and the description
     */
    List<String> drawnTexts(int index) {
        var list = reportList();

        return AppDriver.readOnEventThread(() -> {
            var texts = new ArrayList<String>();
            collectVisibleTexts(cellOf(list, index), texts);

            return texts;
        });
    }

    /**
     * @return the {@link #drawnTexts} of each change row, in list order
     */
    List<List<String>> drawnChangeRows() {
        // The change rows come before every lint row.
        return IntStream.range(0, changeRowCount()).mapToObj(this::drawnTexts).toList();
    }

    private static <T> Component cellOf(JList<T> list, int index) {
        return list.getCellRenderer()
            .getListCellRendererComponent(list, list.getModel().getElementAt(index), index, false, false);
    }

    private static void collectVisibleTexts(Component component, List<String> texts) {
        if (!component.isVisible()) {
            return;
        }

        if (component instanceof JTextComponent text) {
            texts.add(text.getText());
        } else if (component instanceof Container container) {
            for (var child : container.getComponents()) {
                collectVisibleTexts(child, texts);
            }
        }
    }

    int changeRowCount() {
        return changeRows().size();
    }

    List<ReportRow.ChangeRow> changeRows() {
        return rows().stream()
            .<ReportRow.ChangeRow>mapMulti((row, sink) -> {
                if (row instanceof ReportRow.ChangeRow changeRow) {
                    sink.accept(changeRow);
                }
            })
            .toList();
    }

    int lintRowOf(Predicate<LintMark> matches) {
        var rows = rows();

        for (var i = 0; i < rows.size(); i++) {
            if (rows.get(i) instanceof ReportRow.LintRow lintRow && matches.test(lintRow.mark())) {
                return i;
            }
        }

        throw new AssertionError("no lint row has the mark");
    }

    ReportRow rowAt(int row) {
        return rows().get(row);
    }

    LintFinding findingOfRow(int row) {
        if (!(rows().get(row) instanceof ReportRow.LintRow lintRow)) {
            throw new AssertionError("row " + row + " is not a lint row");
        }

        return lintRow.finding();
    }

    static boolean isRepeatMark(LintMark mark) {
        return mark instanceof LintMark.Flagged && mark.element().getType().isRepeat();
    }

    static boolean isMissingLyricMark(LintMark mark) {
        return mark instanceof LintMark.MissingLyric;
    }

    static String toolTipTextOf(LintFinding finding) {
        return ToolTip.of(new ToolTip.Section(finding.heading().text(), finding.description())).html();
    }

    Collection<JToolTip> showingToolTips() {
        return app.showingComponentsOf(JToolTip.class);
    }

    private JToolTip theShowingToolTip() {
        var toolTips = showingToolTips();
        assertThat(toolTips).as("one tooltip shows").hasSize(1);

        return toolTips.iterator().next();
    }

    String showingToolTipText() {
        return AppDriver.readOnEventThread(theShowingToolTip()::getTipText);
    }

    /** Fails unless one tooltip shows, in the font and the colors that the theme gives a tooltip. */
    void assertTheShowingToolTipLooksStandard() {
        var toolTip = theShowingToolTip();
        var look = AppDriver.readOnEventThread(() -> ToolTipLook.of(toolTip));
        var standardLook = AppDriver.readOnEventThread(() -> ToolTipLook.of(new JToolTip()));

        assertThat(look).as("the look of the tooltip").isEqualTo(standardLook);
    }

    private record ToolTipLook(Font font, Color background, Color foreground) {

        static ToolTipLook of(JToolTip toolTip) {
            return new ToolTipLook(
                toolTip.getFont(),
                toolTip.getBackground(),
                toolTip.getForeground()
            );
        }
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
     * The tooltip manager's delays are left as they are.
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

    Rectangle markBoundsOnScreen(int lineIndex, LintMark mark) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            var rectSs = LintMarkGeometry.boundsSs(mark, lineComponent.requireLayoutResult());
            var bounds = score.layoutRectInLine(lineComponent, rectSs);
            var origin = lineComponent.getLocationOnScreen();
            bounds.translate(origin.x, origin.y);

            return bounds;
        });
    }

    Rectangle showingToolTipBoundsOnScreen() {
        var toolTip = theShowingToolTip();

        return AppDriver.readOnEventThread(() -> new Rectangle(toolTip.getLocationOnScreen(), toolTip.getSize()));
    }

    Point missingLyricScreenPoint(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(location.lineIndex());
            var layoutResult = lineComponent.requireLayoutResult();
            var placeholder = layoutResult.getLyricPlaceholder(score.song().elementAt(location));
            assertThat(placeholder).as("a \"?\" marks the missing lyric").isNotNull();

            return score.layoutCenterOnScreen(lineComponent, layoutResult.lyricBoxRectSs(placeholder));
        });
    }
}
