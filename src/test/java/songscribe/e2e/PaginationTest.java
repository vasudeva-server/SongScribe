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
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.print.PrinterException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.dom.Line;
import songscribe.dom.PageMargins;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.FlatLafKey;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.ShowHideAction;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.score.PreviewElementOverlay;
import songscribe.ui.dialog.PageSetupDialog;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.dialog.PrintingWindow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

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

    /** A time at which the printing window, which stays for 2 seconds, is still on screen. */
    private static final long JUST_BEFORE_MINIMUM_MS = 1_700;

    private static final long WINDOW_TIMEOUT_MS = 10_000;

    /** The copyright line is wider than a page's width divided by this, and a page number is not. */
    private static final int COPYRIGHT_LINE_MIN_WIDTH_DIVISOR = 4;

    /** How far the place of a text of the footer can be from where it is meant to be. */
    private static final int FOOTER_TOLERANCE_VIEW_PX = 2;

    private final DialogDriver dialogs = new DialogDriver(app);

    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);

    private final UndoDriver undo = new UndoDriver(app);

    private PaperSize storedPageSize = PaperSize.LETTER;

    /** The preferences that the View menu changes. */
    private static final List<PrefsKey<Boolean>> VIEW_KEYS = List.of(
        PrefsKey.SHOW_COPYRIGHT,
        PrefsKey.SHOW_MARGINS,
        PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS);

    private List<Boolean> storedViewValues = List.of();

    @BeforeEach
    void useLetterSizeAndTheDefaultView() {
        storedPageSize = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PAGE_SIZE));
        storedViewValues = AppDriver.readOnEventThread(() -> VIEW_KEYS.stream().map(Prefs::get).toList());
        setPageSize(PaperSize.LETTER);
        setViewValues(List.of(false, false, false));
    }

    @AfterEach
    void restoreThePreferences() {
        setPageSize(storedPageSize);
        setViewValues(storedViewValues);
        app.forgetCurrentFile();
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
        Consumer<ScoreDriver> loadSong,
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
                score -> score.loadFixture(SongFixture.TWO_PAGES),
                () -> AppDriver.actions().showHideCopyrightAction,
                PaginationTest::isCopyrightDrawn,
                Strings.ACTION_VIEW_COPYRIGHT_SHOW,
                Strings.ACTION_VIEW_COPYRIGHT_HIDE),
            new ShowHideCase(
                "the margins",
                ScoreDriver::newSong,
                () -> AppDriver.actions().showHideMarginsAction,
                PaginationTest::areMarginsOutlined,
                Strings.ACTION_VIEW_MARGINS_SHOW,
                Strings.ACTION_VIEW_MARGINS_HIDE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("showHideCases")
    void testTheViewMenuShowsAndHidesAndNamesWhatItDoesNext(ShowHideCase testCase) {
        testCase.loadSong().accept(score);
        testCase.assertShown(false);

        app.clickMenuItem(testCase.action().get());
        testCase.assertShown(true);

        app.clickMenuItem(testCase.action().get());
        testCase.assertShown(false);
    }

    /**
     * @return whether the copyright line is on both pages of the song of two pages, having checked
     *     that the number of the second page is at the right margin in both cases
     */
    private static boolean isCopyrightDrawn() {
        var shown = Stream.of(FIRST_PAGE, SECOND_PAGE)
            .map(pageIndex -> ScoreDriver.footerInk(ScoreDriver.footerRow(pageIndex)).width
                > ScoreDriver.pageBounds(pageIndex).width / COPYRIGHT_LINE_MIN_WIDTH_DIVISOR)
            .distinct()
            .toList();
        assertThat(shown).as("the line is on both pages or on neither").hasSize(1);

        var ink = ScoreDriver.footerInk(ScoreDriver.footerRow(SECOND_PAGE));
        var marginRight = AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();

            return scoreView.getViewScale().toViewPx(scoreView.getSong().getPageSetup().margins().right()).positionPx();
        });
        assertThat(ink.getMaxX()).as("the right end of the number").isCloseTo(
            ScoreDriver.pageBounds(SECOND_PAGE).getMaxX() - marginRight, within((double) FOOTER_TOLERANCE_VIEW_PX));

        return shown.getFirst();
    }

    private static boolean areMarginsOutlined() {
        var margin = PageMargins.PRINTABLE_MARGIN;
        var isPrintableAreaOutlined = isOutlined(
            new PageMargins(margin, margin, margin, margin), FlatLafKey.SCORE_PRINTABLE_AREA_COLOR);
        var pageMargins = AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getSong().getPageSetup().margins());
        assertThat(isOutlined(pageMargins, FlatLafKey.SCORE_PAGE_MARGINS_COLOR))
            .as("the page margins are outlined together with the printable area")
            .isEqualTo(isPrintableAreaOutlined);

        return isPrintableAreaOutlined;
    }

    /**
     * @return whether each side of the first page has an outline in the color of {@code colorKey} just
     *     outside the area that {@code margins} leave
     */
    private static boolean isOutlined(PageMargins margins, FlatLafKey<Color> colorKey) {
        var color = AppDriver.readOnEventThread(colorKey::get);
        var image = PixelCapture.capture(ScoreDriver.scoreView());
        var page = ScoreDriver.pageBounds(FIRST_PAGE);
        var sides = AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();
            var viewScale = scoreView.getViewScale();
            var paper = scoreView.getSong().getPageSetup().paper();
            var left = viewScale.toViewPx(margins.left()).positionPx();
            var top = viewScale.toViewPx(margins.top()).positionPx();
            var right = viewScale.toViewPx(new Ss(paper.width().value() - margins.right().value())).positionPx();
            var bottom = viewScale.toViewPx(new Ss(paper.height().value() - margins.bottom().value())).positionPx();
            var centerX = (int) page.getCenterX();
            var centerY = (int) page.getCenterY();

            return List.of(
                new Point(page.x + left - 1, centerY),
                new Point(page.x + right, centerY),
                new Point(centerX, page.y + top - 1),
                new Point(centerX, page.y + bottom));
        });
        var outlined = sides.stream()
            .filter(side -> PixelCapture.containsColor(image, new Rectangle(side.x, side.y, 1, 1), color))
            .toList();
        assertThat(outlined).as("the outline is on every side or on none").isIn(List.of(), sides);

        return !outlined.isEmpty();
    }

    @Test
    void testAlwaysShowPageNumbersNumbersASongOfOnePage() {
        score.newSong();
        var action = AppDriver.actions().alwaysShowPageNumbersAction;
        assertThat(AppDriver.readOnEventThread(() -> action.getValue(Action.NAME))).as("the menu item")
            .isEqualTo(Strings.ACTION_VIEW_PAGE_NUMBERS_ALWAYS.get());
        assertThat(isFirstPageNumbered()).as("numbered by default").isFalse();

        app.clickMenuItem(action);
        assertThat(isFirstPageNumbered()).as("numbered when the item is checked").isTrue();
        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("checked").isTrue();

        app.clickMenuItem(action);
        assertThat(isFirstPageNumbered()).as("numbered when the item is not checked").isFalse();
        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("checked").isFalse();
    }

    /** The copyright line must be hidden, so that only a number can be in the footer row. */
    private static boolean isFirstPageNumbered() {
        return !ScoreDriver.footerInk(ScoreDriver.footerRow(FIRST_PAGE)).isEmpty();
    }

    @Test
    void testAClickOnANoteOnTheSecondPageSelectsIt() {
        score.loadFixture(SongFixture.TWO_PAGES);
        var note = new ElementLocation(ScoreDriver.firstLineOn(SECOND_PAGE), 0);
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
        // A page that is higher than the view lets the last page go to the top of the view.
        score.zoomTo(ZoomStop.HIGHEST);
        assertThat(ScoreDriver.linePlacements().getLast().pageIndex()).as("the song has two pages").isEqualTo(SECOND_PAGE);
        assertThat(pageIndicatorText()).startsWith(Strings.STATUS_PAGE_NUMBER.format(1));
        var pageCountLabel = app.robot().finder().findByName(ComponentNames.PAGE_COUNT_LABEL, JLabel.class);
        assertThat(AppDriver.readOnEventThread(pageCountLabel::getText)).isEqualTo(Strings.STATUS_PAGE_COUNT.format(2));

        var secondPageItem = Strings.STATUS_PAGE_NUMBER.format(2);
        app.openPopup(pageButton(), secondPageItem, JMenuItem.class::isInstance);
        app.click(app.showingComponentsOf(JMenuItem.class).stream()
            .filter(item -> secondPageItem.equals(item.getText()))
            .findFirst()
            .orElseThrow());

        assertThat(pageIndicatorText()).startsWith(Strings.STATUS_PAGE_NUMBER.format(2));
        assertThat(score.viewRect().y).as("the top of the view is the top of the gap above page 2")
            .isEqualTo(gapBelow(FIRST_PAGE).y);

        app.openPopup(pageButton(), secondPageItem, JMenuItem.class::isInstance);
        assertThat(app.showingComponentsOf(JMenuItem.class).stream().filter(JMenuItem::isSelected))
            .extracting(JMenuItem::getText)
            .as("the checked page")
            .containsExactly(secondPageItem);
        var highlighted = AppDriver.readOnEventThread(
            () -> List.of(MenuSelectionManager.defaultManager().getSelectedPath()).getLast());
        assertThat(highlighted).as("the highlighted item").isInstanceOfSatisfying(
            JMenuItem.class, item -> assertThat(item.getText()).isEqualTo(secondPageItem));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
    }

    @Test
    void testAChangeOfThePageSizeResizesThePagesAndKeepsEveryLineOnItsPage() {
        score.loadFixture(SongFixture.TWO_PAGES);
        var letterPage = pageInView(FIRST_PAGE).getSize();

        var dialog = dialogs.awaitDialogFromMenu(AppDriver.actions().pageSetupAction, PageSetupDialog.class);
        dialog.radioButton(PageSetupDialog.A4_RADIO).click();
        dialogs.pressOk(dialog);

        assertThat(pageInView(FIRST_PAGE).getSize()).as("the size of a page").isNotEqualTo(letterPage);
        var placements = ScoreDriver.linePlacements();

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
        assertThat(ScoreDriver.linePlacements().getLast().pageIndex())
            .as("a second page is below the gap")
            .isEqualTo(SECOND_PAGE);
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
    void testAChangeOfThePageSizePreferenceKeepsTheOpenSongAndSizesTheNextOne() {
        score.newSong();
        var letterPage = pageInView(FIRST_PAGE).getSize();

        var preferences = dialogs.openPreferences();
        preferences.radioButton(PreferencesDialog.A4_RADIO).click();
        app.robot().waitForIdle();

        assertThat(pageInView(FIRST_PAGE).getSize()).as("the page of the open song").isEqualTo(letterPage);

        app.robot().close(preferences.target());
        app.robot().waitForIdle();
        app.clickMenuItem(AppDriver.actions().newAction);

        assertThat(AppDriver.readOnEventThread(() -> score.song().getPageSetup().paper()))
            .as("the paper of the new song")
            .isEqualTo(PaperSize.A4);
        assertThat(pageInView(FIRST_PAGE).getSize()).as("the page of the new song").isNotEqualTo(letterPage);
    }

    @Test
    void testAFileWithContradictoryMarginsOpensModifiedWithOneAlertAndAReport() throws URISyntaxException {
        score.newSong();

        app.openFile(Fixtures.file(SongFixture.CONTRADICTORY_MARGINS.fileName()));

        var alert = dialogs.awaitAlert();
        alert.requireTitle(Strings.ALERT_TITLE_PAGE_MARGINS.get());
        assertThat(dialogs.messageOf(alert)).isEqualTo(Strings.ALERT_PAGE_MARGINS_UNUSABLE.get());
        dialogs.dismissAlert(alert);
        app.pause();
        dialogs.assertNoAlertShows("one alert shows");
        assertThat(messages.drawnChangeRows()).singleElement().satisfies(row -> assertThat(row)
            .contains(ChangeHeading.PAGE_MARGINS_CHANGED.text(), ChangeReason.General.PAGE_MARGINS_UNUSABLE.text()));
        assertThat(undo.isModified()).as("the song opens modified").isTrue();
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

    private void setPageSize(PaperSize pageSize) {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PAGE_SIZE, pageSize));
        app.pause();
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

    private JButton pageButton() {
        return app.robot().finder().findByName(ComponentNames.PAGE_INDICATOR_BUTTON, JButton.class);
    }

    private String pageIndicatorText() {
        return AppDriver.readOnEventThread(() -> pageButton().getText());
    }
}
