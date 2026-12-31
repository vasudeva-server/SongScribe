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

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.print.PrinterException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.ElementLocation;
import songscribe.dom.Line;
import songscribe.dom.Ss;
import songscribe.layout.PageModel;
import songscribe.layout.ScorePages.Content;
import songscribe.layout.ScorePages.Placement;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.ShowHideAction;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.score.PreviewElementOverlay;
import songscribe.ui.dialog.PrintingWindow;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pages of the score on the screen, what a pointer does between them, the page indicator, and
 * what stands between the song and a print.
 */
class PaginationTest extends E2ETest {

    private static final int FIRST_PAGE = 0;

    private static final int SECOND_PAGE = 1;

    /** How far above the bottom edge of a page the pointer is, so that the ghost there reaches past it. */
    private static final int ABOVE_PAGE_EDGE_VIEW_PX = 2;

    /** The nearest and the farthest that the midline is above the bottom edge of the page. */
    private static final double MIN_MIDLINE_ABOVE_EDGE_SS = 1.0;

    private static final double MAX_MIDLINE_ABOVE_EDGE_SS = 4.5;

    /** How far two view positions can differ through rounding alone. */
    private static final int ROUNDING_VIEW_PX = 1;

    /** A time at which the printing window, which stays for 2 seconds, is still on screen. */
    private static final long JUST_BEFORE_MINIMUM_MS = 1_700;

    private static final long WINDOW_TIMEOUT_MS = 10_000;

    private final DialogDriver dialogs = new DialogDriver(app);

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    private PageModel.Size storedPageSize = PageModel.Size.LETTER;

    /** The preferences that the View menu changes. */
    private static final List<PrefsKey<Boolean>> VIEW_KEYS = List.of(
        PrefsKey.SHOW_COPYRIGHT, PrefsKey.SHOW_PRINTABLE_AREA, PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS);

    private List<Boolean> storedViewValues = List.of();

    @BeforeEach
    void useLetterSizeAndTheDefaultView() {
        storedPageSize = AppDriver.readOnEventThread(PageModel::getSize);
        storedViewValues = AppDriver.readOnEventThread(() -> VIEW_KEYS.stream().map(Prefs::get).toList());
        setPageSize(PageModel.Size.LETTER);
        setViewValues(List.of(false, false, false));
    }

    @AfterEach
    void restoreThePreferences() {
        setPageSize(storedPageSize);
        setViewValues(storedViewValues);
    }

    private void setViewValues(List<Boolean> values) {
        GuiActionRunner.execute(() -> {
            for (var i = 0; i < values.size(); i++) {
                Prefs.put(VIEW_KEYS.get(i), values.get(i));
            }
        });
        app.pause();
    }

    private record ShowHideCase(
        String description,
        Supplier<ShowHideAction> action,
        BooleanSupplier isDrawn,
        Strings.PlainKey showName,
        Strings.PlainKey hideName
    ) {

        @Override
        public String toString() {
            return description;
        }

        private void assertShown(boolean shown) {
            assertThat(isDrawn.getAsBoolean()).as("it is drawn").isEqualTo(shown);

            var name = AppDriver.readOnEventThread(() -> action.get().getValue(Action.NAME));
            assertThat(name).as("the menu item").isEqualTo((shown ? hideName : showName).get());
        }
    }

    static Stream<ShowHideCase> showHideCases() {
        return Stream.of(
            new ShowHideCase(
                "the copyright line",
                () -> AppDriver.actions().showHideCopyrightAction,
                PaginationTest::isCopyrightDrawn,
                Strings.ACTION_VIEW_COPYRIGHT_SHOW,
                Strings.ACTION_VIEW_COPYRIGHT_HIDE),
            new ShowHideCase(
                "the printable area",
                () -> AppDriver.actions().showHidePrintableAreaAction,
                PaginationTest::isPrintableAreaOutlined,
                Strings.ACTION_VIEW_PRINTABLE_AREA_SHOW,
                Strings.ACTION_VIEW_PRINTABLE_AREA_HIDE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("showHideCases")
    void testTheViewMenuShowsAndHidesAndNamesWhatItDoesNext(ShowHideCase testCase) {
        score.newSong();
        testCase.assertShown(false);

        app.clickMenuItem(testCase.action().get());
        testCase.assertShown(true);

        app.clickMenuItem(testCase.action().get());
        testCase.assertShown(false);
    }

    private static boolean isCopyrightDrawn() {
        var area = AppDriver.readOnEventThread(() -> ScoreDriver.copyrightLine().getBounds());
        assertThat(area.isEmpty()).as("the copyright line has a place on the page").isFalse();

        return PixelCapture.inkAmount(PixelCapture.capture(ScoreDriver.scoreView().getMainPanel()), area) > 0;
    }

    private static int printableMarginViewPx() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView()
            .getViewScale()
            .toViewPx(DocumentScale.toSs(PageModel.getPrintableMargin()))
            .positionPx());
    }

    /** @return whether each side of the first page has the outline just outside its printable margin */
    private static boolean isPrintableAreaOutlined() {
        var image = PixelCapture.capture(ScoreDriver.scoreView());
        var page = AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getMainPanel().shownPageStack().pageBounds(FIRST_PAGE));
        var edge = printableMarginViewPx() - 1;
        var centerX = (int) page.getCenterX();
        var centerY = (int) page.getCenterY();
        var sides = List.of(
            new Point(page.x + edge, centerY),
            new Point(page.x + page.width - 1 - edge, centerY),
            new Point(centerX, page.y + edge),
            new Point(centerX, page.y + page.height - 1 - edge));
        var outlined = sides.stream()
            .filter(side -> PixelCapture.containsColor(
                image, new Rectangle(side.x, side.y, 1, 1), ScoreColors.PRINTABLE_AREA_COLOR))
            .toList();
        assertThat(outlined).as("the outline is on every side or on none").isIn(List.of(), sides);

        return !outlined.isEmpty();
    }

    @Test
    void testAlwaysShowPageNumbersNumbersASongOfOnePage() {
        score.newSong();
        var action = AppDriver.actions().alwaysShowPageNumbersAction;
        assertThat(isFirstPageNumbered()).as("numbered by default").isFalse();

        app.clickMenuItem(action);
        assertThat(isFirstPageNumbered()).as("numbered when the item is checked").isTrue();
        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("checked").isTrue();

        app.clickMenuItem(action);
        assertThat(isFirstPageNumbered()).as("numbered when the item is not checked").isFalse();
        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("checked").isFalse();
    }

    private static boolean isFirstPageNumbered() {
        var image = PixelCapture.capture(ScoreDriver.scoreView());
        var page = AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getMainPanel().shownPageStack().pageBounds(FIRST_PAGE));
        var margin = printableMarginViewPx();

        // The bottom margin of a page is twice the printable margin, and the number stands in its upper half.
        var area = new Rectangle(page.x, page.y + page.height - 2 * margin, page.width, margin + ROUNDING_VIEW_PX);

        return !PixelCapture.inkBounds(image, area).isEmpty();
    }

    @Test
    void testAClickOnANoteOnTheSecondPageSelectsIt() {
        score.loadFixture(SongFixture.TWO_PAGES);
        var note = new ElementLocation(firstLineOn(SECOND_PAGE), 0);
        scrollIntoView(score.lineBoundsInView(note.lineIndex()));

        score.selectNote(note);

        var selection = Objects.requireNonNull(score.selection());
        assertThat(selection.startLocation()).isEqualTo(note);
    }

    @Test
    void testAClickInTheGapBetweenTwoPagesNeitherClearsTheSelectionNorInsertsAnything() {
        score.loadFixture(SongFixture.TWO_PAGES);
        score.selectNote(new ElementLocation(ScoreDriver.FIRST_LINE, 0));
        var selected = score.selection();
        assertThat(selected).as("the note is selected").isNotNull();
        var elementCount = elementCountOfSong();

        var gap = gapBelow(FIRST_PAGE);
        scrollIntoView(gap);
        app.clickAt(screenPointOf(new Point((int) gap.getCenterX(), (int) gap.getCenterY())));

        assertThat(score.selection()).as("the selection after a click in the gap").isEqualTo(selected);

        score.enterEditMode();
        scrollIntoView(gap);
        app.clickAt(screenPointOf(new Point((int) gap.getCenterX(), (int) gap.getCenterY())));

        assertThat(elementCountOfSong()).as("the elements of the song").isEqualTo(elementCount);
    }

    @Test
    void testTheStatusBarNamesThePageAndAChoiceInItsMenuGoesThere() {
        score.loadFixture(SongFixture.TWO_PAGES);
        assertThat(lines().getLast().pageIndex()).as("the song has two pages").isEqualTo(SECOND_PAGE);
        assertThat(pageIndicatorText()).startsWith(Strings.STATUS_PAGE_INDICATOR.format(1, 2));

        var secondPageItem = Strings.STATUS_PAGE_ITEM.format(2);
        app.openPopup(pageButton(), secondPageItem, JMenuItem.class::isInstance);
        app.click(app.showingComponentsOf(JMenuItem.class).stream()
            .filter(item -> secondPageItem.equals(item.getText()))
            .findFirst()
            .orElseThrow());

        assertThat(pageIndicatorText()).startsWith(Strings.STATUS_PAGE_INDICATOR.format(2, 2));
        assertThat(score.viewRect().contains(score.viewRect().x, pageInView(SECOND_PAGE).y))
            .as("the top of page 2 is in the view")
            .isTrue();
    }

    @Test
    void testAChangeOfThePageSizeResizesThePagesAndKeepsEveryLineOnItsPage() {
        score.loadFixture(SongFixture.TWO_PAGES);
        var letterPage = pageInView(FIRST_PAGE).getSize();

        setPageSize(PageModel.Size.A4);

        assertThat(pageInView(FIRST_PAGE).getSize()).as("the size of a page").isNotEqualTo(letterPage);
        var placements = lines();

        for (var i = 0; i < placements.size(); i++) {
            var page = pageInView(placements.get(i).pageIndex());
            var line = score.lineBoundsInView(i);

            assertThat(line.isEmpty()).as("line %d has bounds", i).isFalse();
            assertThat(page.contains(line)).as("line %d, at %s, is in its page %s", i, line, page).isTrue();
        }
    }

    @Test
    void testTheNotePreviewNearTheBottomEdgeOfAPageDoesNotPaintInTheGap() {
        score.loadFixture(SongFixture.STAFF_NEAR_PAGE_BOTTOM);
        score.enterEditMode();
        var page = pageInView(FIRST_PAGE);
        var midlineY = midlineInView(FIRST_PAGE);
        var midlineAboveEdgeSs = AppDriver.readOnEventThread(() -> (page.y + page.height - midlineY)
            / ScoreDriver.scoreView().getViewScale().toViewPx(new Ss(1)).value());
        assertThat(midlineAboveEdgeSs).as("the midline is near the bottom edge of the page")
            .isBetween(MIN_MIDLINE_ABOVE_EDGE_SS, MAX_MIDLINE_ABOVE_EDGE_SS);

        var line = score.lineBoundsInView(ScoreDriver.FIRST_LINE);
        var pointer = new Point((int) line.getCenterX(), page.y + page.height - ABOVE_PAGE_EDGE_VIEW_PX);
        scrollIntoView(line);
        app.robot().moveMouse(screenPointOf(pointer));
        app.pause();

        assertThat(score.isGhostShowing()).as("the preview shows").isTrue();
        var overlays = AppDriver.readOnEventThread(() -> Arrays.stream(ScoreDriver.scoreView().getComponents())
            .filter(component -> component instanceof PreviewElementOverlay && component.isShowing())
            .map(this::boundsInView)
            .toList());
        assertThat(overlays).isNotEmpty().allSatisfy(overlay ->
            assertThat(page.contains(overlay)).as("the preview %s is in the page %s", overlay, page).isTrue());
    }

    @Test
    void testAnOpenLyricEditorStaysOnItsLineWhenANewPageSizeMovesTheLine() {
        score.loadFixture(SongFixture.TWO_PAGES);
        var note = new ElementLocation(firstLineOn(SECOND_PAGE), 0);
        scrollIntoView(score.lineBoundsInView(note.lineIndex()));
        lyrics.openLyricEditorOn(note);
        var lineBefore = score.lineBoundsInView(note.lineIndex());
        var offsetBefore = editorOffsetFrom(lineBefore);

        setPageSize(PageModel.Size.A4);

        var lineAfter = score.lineBoundsInView(note.lineIndex());
        assertThat(lineAfter.getLocation()).as("the new page size moves the line")
            .isNotEqualTo(lineBefore.getLocation());
        lyrics.assertEditorOn(note, "the editor stays on its note");
        var offsetAfter = editorOffsetFrom(lineAfter);
        assertThat(offsetAfter.y).as("the editor's place below the top of its line")
            .isBetween(offsetBefore.y - ROUNDING_VIEW_PX, offsetBefore.y + ROUNDING_VIEW_PX);
        assertThat(offsetAfter.x).as("the editor's place from the left of its line")
            .isBetween(offsetBefore.x - ROUNDING_VIEW_PX, offsetBefore.x + ROUNDING_VIEW_PX);

        lyrics.closeEditor();
    }

    @ParameterizedTest
    @EnumSource(value = SongFixture.class, names = {"OVERFULL_LINE", "TITLE_THAT_DOES_NOT_FIT"})
    void testPrintOnASongThatDoesNotFitShowsTheRefusal(SongFixture fixture) {
        score.loadFixture(fixture);

        // The app warns of a line that does not fit when it first shows it, and never of a title.
        if (fixture == SongFixture.OVERFULL_LINE) {
            dialogs.dismissOverflowWarning();
        }

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().printAction);

        assertThat(dialogs.messageOf(alert)).contains(Strings.ALERT_PRINT_CONTENT_DOES_NOT_FIT.get());
        dialogs.dismissAlert(alert);
    }

    @Test
    void testThePrintingWindowShowsItsTextStaysForTheMinimumTimeAndClosesByItself() throws Exception {
        score.newSong();
        var startNanos = System.nanoTime();
        var outcome = showPrintingWindow(() -> {
        });

        var window = awaitPrintingWindow();
        Thread.sleep(Math.max(0, JUST_BEFORE_MINIMUM_MS - TimeUnit.NANOSECONDS.toMillis(
            System.nanoTime() - startNanos)));
        assertThat(AppDriver.readOnEventThread(window::isShowing)).as("still on screen").isTrue();

        assertThat(outcome.await()).as("what the window threw").isNull();
        assertThat(AppDriver.readOnEventThread(window::isShowing)).as("closed").isFalse();
    }

    @Test
    void testThePrintingWindowClosesAndPassesOnWhatAFailedJobThrows() throws Exception {
        score.newSong();
        var failure = new PrinterException("the job failed");

        var outcome = showPrintingWindow(() -> {
            throw failure;
        });

        assertThat(outcome.await()).isSameAs(failure);
        assertThat(showingPrintingWindows()).isEmpty();
    }

    /** What {@link PrintingWindow#show} threw, when it has returned. */
    private static final class Outcome {

        private final CountDownLatch done = new CountDownLatch(1);
        private final AtomicReference<@Nullable PrinterException> thrown = new AtomicReference<>();

        private @Nullable PrinterException await() throws InterruptedException {
            assertThat(done.await(WINDOW_TIMEOUT_MS, TimeUnit.MILLISECONDS)).as("the window closes").isTrue();

            return thrown.get();
        }
    }

    private Outcome showPrintingWindow(PrintingWindow.Job job) {
        var outcome = new Outcome();

        // Not through GuiActionRunner: show returns only when the window has closed.
        SwingUtilities.invokeLater(() -> {
            try {
                PrintingWindow.show(AppDriver.mainFrame(), job);
            } catch (PrinterException e) {
                outcome.thrown.set(e);
            } finally {
                outcome.done.countDown();
            }
        });

        return outcome;
    }

    private static List<JDialog> showingPrintingWindows() {
        return AppDriver.readOnEventThread(() -> Arrays.stream(Window.getWindows())
            .filter(window -> window instanceof JDialog dialog
                && dialog.isShowing()
                && dialog.getContentPane() instanceof JLabel label
                && Strings.DIALOG_PRINT_PROGRESS.get().equals(label.getText()))
            .map(JDialog.class::cast)
            .toList());
    }

    private JDialog awaitPrintingWindow() {
        var deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WINDOW_TIMEOUT_MS);
        var windows = showingPrintingWindows();

        while (windows.isEmpty() && System.nanoTime() < deadline) {
            app.pause();
            windows = showingPrintingWindows();
        }

        assertThat(windows).as("the printing window shows its text").hasSize(1);

        return windows.getFirst();
    }

    private void setPageSize(PageModel.Size pageSize) {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PAGE_SIZE, pageSize));
        app.pause();
    }

    private static List<Placement<Content.StaffLine>> lines() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().pages().lines());
    }

    private static int firstLineOn(int pageIndex) {
        var placements = lines();

        for (var i = 0; i < placements.size(); i++) {
            if (placements.get(i).pageIndex() == pageIndex) {
                return i;
            }
        }

        throw new AssertionError("no line is on page " + pageIndex);
    }

    private int elementCountOfSong() {
        return AppDriver.readOnEventThread(
            () -> score.song().getLines().stream().mapToInt(Line::elementCount).sum());
    }

    /** Only on the event thread. */
    private Rectangle boundsInView(Component component) {
        return SwingUtilities.convertRectangle(
            component.getParent(), component.getBounds(), score.viewport().getView());
    }

    private Rectangle pageInView(int pageIndex) {
        return AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();

            return SwingUtilities.convertRectangle(
                scoreView,
                scoreView.getMainPanel().shownPageStack().pageBounds(pageIndex),
                score.viewport().getView());
        });
    }

    private Rectangle gapBelow(int pageIndex) {
        var upper = pageInView(pageIndex);
        var lower = pageInView(pageIndex + 1);

        return new Rectangle(upper.x, upper.y + upper.height, upper.width, lower.y - upper.y - upper.height);
    }

    /** The Y of the staff midline of the first line, which is on {@code pageIndex}, in the view. */
    private int midlineInView(int pageIndex) {
        var pageTop = pageInView(pageIndex).y;

        return AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();
            var pageStack = scoreView.getMainPanel().shownPageStack();
            var placement = scoreView.pages().lines().get(ScoreDriver.FIRST_LINE);
            var midlineY = pageStack.contentY(placement.pageIndex(), placement.top())
                + scoreView.getViewScale()
                    .toViewPx(new Ss(placement.content().layout().paintAboveMidlineSs()))
                    .positionPx();

            return pageTop + midlineY - pageStack.pageBounds(pageIndex).y;
        });
    }

    private void scrollIntoView(Rectangle boundsInView) {
        GuiActionRunner.execute(
            () -> ((JComponent) score.viewport().getView()).scrollRectToVisible(new Rectangle(boundsInView)));
        app.pause();
    }

    private Point screenPointOf(Point viewPoint) {
        return AppDriver.readOnEventThread(() -> {
            var point = new Point(viewPoint);
            SwingUtilities.convertPointToScreen(point, score.viewport().getView());

            return point;
        });
    }

    /** Where the open lyric editor is, measured from the top left of its line. */
    private Point editorOffsetFrom(Rectangle lineInView) {
        var editorBounds = AppDriver.readOnEventThread(() -> boundsInView(lyrics.activeEditor()));

        return new Point(editorBounds.x - lineInView.x, editorBounds.y - lineInView.y);
    }

    private JButton pageButton() {
        return app.robot().finder().findByName(ComponentNames.PAGE_INDICATOR_BUTTON, JButton.class);
    }

    private String pageIndicatorText() {
        return AppDriver.readOnEventThread(() -> pageButton().getText());
    }
}
