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
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JToolTip;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JListFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;

import songscribe.dom.ElementType;
import songscribe.lint.LintFinding;
import songscribe.lint.LintMark;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.report.ReportRow;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ReportPanel;
import songscribe.ui.component.score.LineComponent;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reads the Messages panel as a user sees it: the rows of its report list, the selected row, and
 * the lint tooltip that the score shows. A change row and a lint row look alike through public
 * API, so a row is told apart by its index: the change rows come first, then one lint row per
 * finding of the song's lint report, in the report's order.
 */
abstract class MessagesPanelE2ETest extends LyricEditorE2ETest {

    protected static final int LINE = 0;

    /**
     * How much longer than the tooltip manager's initial delay a test waits for a hover tooltip,
     * for the robot's pointer motion and the event queue.
     */
    private static final int HOVER_TOOLTIP_MARGIN_MS = 5_000;

    /** The element index of each element that {@link #buildANoteAnOpenRepeatAndARest} inserts. */
    protected static final int NOTE = 0;
    protected static final int REPEAT = 1;
    protected static final int REST = 2;

    private @Nullable File openedFile = null;

    /** Opens {@code file} as File &gt; Open does, and takes it out of the recent documents at the end of the class. */
    protected void openFile(File file) {
        openedFile = file;
        GuiActionRunner.execute(() -> MainFrame.getInstance().handleOpenFile(file));
        pause();
    }

    @AfterAll
    void forgetTheOpenedFile() {
        var file = openedFile;

        if (file != null) {
            GuiActionRunner.execute(() -> {
                RecentDocumentsManager.remove(file.toPath().toAbsolutePath());
                MainFrame.getInstance().setCurrentFile(null);
            });
        }
    }

    /**
     * Builds line {@value #LINE}: a note with no lyric, a left repeat with no right repeat after
     * it, and a rest. The lint report then has one finding on the note and one on the repeat.
     */
    protected void buildANoteAnOpenRepeatAndARest() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        selectDuration(actionFor(Actions.REPEAT_ACTIONS, ElementType.REPEAT_LEFT));
        clickAt(insertionPoint(LINE, MIDDLE_STAFF_LINE));
        performLayout(LINE);
        insertQuarterRestAt(insertionPoint(LINE, MIDDLE_STAFF_LINE));

        assertThat(GuiActionRunner.execute(() -> song().getLine(LINE).getElement(REPEAT).getType()))
            .as("the left repeat stands between the note and the rest")
            .isEqualTo(ElementType.REPEAT_LEFT);
        assertThat(findings()).as("one finding on the note and one on the repeat").hasSize(2);
    }

    /**
     * Inserts a quarter rest at the screen point. A click on a duration turns rest mode off, so
     * the duration is chosen first.
     */
    protected void insertQuarterRestAt(Point screenPoint) {
        enterEditMode();
        selectDuration(Actions.QUARTER_NOTE_ACTION);
        enableRestMode();
        clickAt(screenPoint);
        performLayout(LINE);
        deselectRestMode();
    }

    protected void showMessagesPanel() {
        if (!isMessagesPanelVisible()) {
            clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel shows").isTrue();
    }

    protected void hideMessagesPanel() {
        if (isMessagesPanelVisible()) {
            clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        }

        assertThat(isMessagesPanelVisible()).as("the Messages panel is hidden").isFalse();
    }

    protected static boolean isMessagesPanelVisible() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> MainFrame.getInstance().isMessagesPanelVisible()));
    }

    protected JList<?> reportList() {
        @SuppressWarnings("unchecked")
        var listType = (Class<JList<?>>) (Class<?>) JList.class;

        return robot.finder().find(new GenericTypeMatcher<>(listType) {
            @Override
            protected boolean isMatching(JList<?> candidate) {
                return SwingUtilities.getAncestorOfClass(ReportPanel.class, candidate) != null;
            }
        });
    }

    protected int rowCount() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> list.getModel().getSize()));
    }

    protected int[] selectedRows() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(list::getSelectedIndices));
    }

    /** Clicks the row with the robot, which leaves the pointer on the row. */
    protected void clickRow(int index) {
        new JListFixture(robot, reportList()).clickItem(index);
        pause();
    }

    protected Point rowScreenPoint(int index) {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var cell = Objects.requireNonNull(list.getCellBounds(index, index));
            var location = list.getLocationOnScreen();

            return new Point(location.x + (int) cell.getCenterX(), location.y + (int) cell.getCenterY());
        }));
    }

    /**
     * Moves the pointer out of the list onto the panel's header, where nothing shows a tooltip.
     */
    protected void movePointerOutOfTheList() {
        var list = reportList();
        var point = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var scrollPane = SwingUtilities.getAncestorOfClass(JScrollPane.class, list);
            var location = scrollPane.getLocationOnScreen();

            return new Point(location.x + scrollPane.getWidth() / 2, location.y - 1);
        }));

        robot.moveMouse(point);
        pause();
    }

    /** The number of elements of line {@value #LINE}, without the final barline that the song maintains. */
    protected int elementCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(LINE).effectiveElementCount()));
    }

    protected List<LintFinding> findings() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLinter().getReport().findings()));
    }

    /** The number of change rows, which come before the lint rows. */
    protected int changeRowCount() {
        return rowCount() - findings().size();
    }

    /** The change rows, as the user reads them. */
    protected List<ReportRow.ChangeRow> changeRows() {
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
    protected int lintRowOf(Predicate<LintMark> matches) {
        var all = findings();

        for (var i = 0; i < all.size(); i++) {
            if (matches.test(all.get(i).mark())) {
                return changeRowCount() + i;
            }
        }

        throw new AssertionError("no finding has the mark");
    }

    /** The finding that the lint row at {@code row} shows. */
    protected LintFinding findingOfRow(int row) {
        return findings().get(row - changeRowCount());
    }

    protected static boolean isRepeatMark(LintMark mark) {
        return mark instanceof LintMark.Flagged && mark.element().getType().isRepeat();
    }

    protected static boolean isMissingLyricMark(LintMark mark) {
        return mark instanceof LintMark.MissingLyric;
    }

    /** The text of the tooltip of a mark that only {@code finding} marks. */
    protected static String toolTipTextOf(LintFinding finding) {
        return UIUtils.toolTipHtml(List.of(new UIUtils.ToolTipSection(finding.heading().text(), null, finding.description())));
    }

    protected Collection<JToolTip> showingToolTips() {
        return robot.finder().findAll(new GenericTypeMatcher<>(JToolTip.class, true) {
            @Override
            protected boolean isMatching(JToolTip candidate) {
                return true;
            }
        });
    }

    /** The text of the one tooltip that shows. */
    protected String showingToolTipText() {
        var toolTips = showingToolTips();
        assertThat(toolTips).as("one tooltip shows").hasSize(1);
        var toolTip = toolTips.iterator().next();

        return Objects.requireNonNull(GuiActionRunner.execute(toolTip::getTipText));
    }

    protected void assertNoToolTipShows(String when) {
        robot.waitForIdle();
        assertThat(showingToolTips()).as(when + ": no tooltip shows").isEmpty();
    }

    protected void assertNoRowSelectedAndNoToolTip(String when) {
        assertThat(selectedRows()).as(when + ": no row is selected").isEmpty();
        assertNoToolTipShows(when);
    }

    /**
     * Rests the pointer on {@code screenPoint} and waits for the tooltip manager to show a
     * tooltip there. The manager's delays are left as they are.
     */
    protected void hoverUntilAToolTipShows(Point screenPoint) {
        robot.moveMouse(screenPoint);

        var timeoutMs = ToolTipManager.sharedInstance().getInitialDelay() + HOVER_TOOLTIP_MARGIN_MS;
        Pause.pause(new Condition("a hover tooltip shows") {
            @Override
            public boolean test() {
                return !showingToolTips().isEmpty();
            }
        }, Timeout.timeout(timeoutMs));
    }

    protected JViewport viewport() {
        return scoreView().getScrollPane().getViewport();
    }

    /** The bounds of a line, in the coordinates of the viewport's view. */
    protected Rectangle lineBoundsInView(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return SwingUtilities.convertRectangle(lineComponent.getParent(), lineComponent.getBounds(), viewport().getView());
        }));
    }

    /** The bounds of an element's hit area, in the coordinates of the viewport's view. */
    protected Rectangle elementBoundsInView(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return SwingUtilities.convertRectangle(
                lineComponent, layoutRectInLine(lineComponent, elementHitRectSs(lineComponent, elementIndex)), viewport().getView());
        }));
    }

    /** The screen point at the center of the "?" that marks the missing lyric of an element. */
    protected Point missingLyricScreenPoint(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var placeholder = layoutResult.getLyricPlaceholder(lineComponent.getLine().getElement(elementIndex));
            assertThat(placeholder).as("a \"?\" marks the missing lyric").isNotNull();

            return layoutCenterOnScreen(lineComponent, layoutResult.lyricBoxRectSs(placeholder));
        }));
    }

    protected Rectangle viewRect() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> viewport().getViewRect()));
    }

    protected void scrollViewTo(Point position) {
        GuiActionRunner.execute(() -> viewport().setViewPosition(position));
        pause();
    }

    /** Call it on the event thread. */
    private static Rectangle2D elementHitRectSs(LineComponent lineComponent, int elementIndex) {
        var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());

        return layoutResult.elementHitRectSs(lineComponent.getLine().getElement(elementIndex));
    }
}
