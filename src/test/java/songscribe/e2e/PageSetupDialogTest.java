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

import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.JLabel;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.dialog.PageSetupDialog;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The Page Setup dialog, and what its OK does to the score. */
class PageSetupDialogTest extends E2ETest {

    private static final int FIRST_PAGE = 0;

    private static final int SECOND_PAGE = 1;

    /** The width of the strip at each side of the footer row that tells which text is there. */
    private static final double FOOTER_SIDE_STRIP_INCHES = 0.5;

    private static final double LEAST_LINE_WIDTH_INCHES = DocumentScale.ssToInches(MarginLimits.LEAST_LINE_WIDTH);

    /** The number that the user must read, whatever production makes of the limit. */
    private static final double SHOWN_LEAST_BOTTOM_INCHES = 0.63;

    private static final double HUNDREDTHS_PER_INCH = 100;

    private static final double ROUNDING = 1e-6;

    /** The width of a Letter page less the default side margins. */
    private static final double DEFAULT_LINE_WIDTH_INCHES = 7.5;

    private static final double INSIDE_INCHES = 1.5;

    private static final double OUTSIDE_INCHES = 0.5;

    private static final int MARGIN_TOLERANCE_VIEW_PX = 2;

    private final DialogDriver dialogs = new DialogDriver(app);

    private final UndoDriver undo = new UndoDriver(app);

    private PaperSize storedPageSize = PaperSize.LETTER;

    private LengthUnit storedUnits = LengthUnit.INCHES;

    private boolean storedShowCopyright = false;

    private boolean storedAlwaysShowPageNumbers = false;

    @BeforeEach
    void useLetterAndInches() {
        GuiActionRunner.execute(() -> {
            storedPageSize = Prefs.get(PrefsKey.PAGE_SIZE);
            storedUnits = Prefs.get(PrefsKey.UNITS);
            storedShowCopyright = Prefs.get(PrefsKey.SHOW_COPYRIGHT);
            storedAlwaysShowPageNumbers = Prefs.get(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS);
            Prefs.put(PrefsKey.PAGE_SIZE, PaperSize.LETTER);
            Prefs.put(PrefsKey.UNITS, LengthUnit.INCHES);
        });
        app.pause();
    }

    @AfterEach
    void restoreThePreferences() {
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.PAGE_SIZE, storedPageSize);
            Prefs.put(PrefsKey.UNITS, storedUnits);
            Prefs.put(PrefsKey.SHOW_COPYRIGHT, storedShowCopyright);
            Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, storedAlwaysShowPageNumbers);
        });
        app.pause();
    }

    @Test
    void testTheMenuAndTheShortcutOpenTheDialogOnThePageSetupOfTheSong() {
        newDefaultSong();
        var action = AppDriver.actions().pageSetupAction;

        var fromMenu = openFromMenu();
        assertShowsTheDefaultSetup(fromMenu);
        dialogs.pressCancel(fromMenu);

        assertThat(AppDriver.readOnEventThread(() -> app.requireShortcutOf(action))).as("the shortcut")
            .isEqualTo(KeyStroke.getKeyStroke(
                KeyEvent.VK_P, UIUtils.MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK));
        var fromShortcut = dialogs.awaitDialog(
            () -> {
                var scoreView = ScoreDriver.scoreView();
                scoreView.requestFocusInWindow();
                app.sendKey(scoreView, app.requireShortcutOf(action));
            },
            PageSetupDialog.class);
        assertShowsTheDefaultSetup(fromShortcut);
        dialogs.pressCancel(fromShortcut);
    }

    @Test
    void testA4AndOkResizeThePagesAndUndoRestoresThem() {
        newDefaultSong();
        var letterPage = ScoreDriver.pageBounds(FIRST_PAGE).getSize();

        var dialog = openFromMenu();
        dialog.radioButton(PageSetupDialog.A4_RADIO).click();
        dialogs.pressOk(dialog);

        assertThat(ScoreDriver.pageBounds(FIRST_PAGE).getSize()).as("the page").isNotEqualTo(letterPage);

        undo.undo();

        assertThat(ScoreDriver.pageBounds(FIRST_PAGE).getSize()).as("the page after Undo").isEqualTo(letterPage);
    }

    @Test
    void testA4MakesTheShownMarginsLegalAtOnce() {
        newDefaultSong();
        var dialog = openFromMenu();
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "1.00");
        enter(dialog, PageSetupDialog.RIGHT_MARGIN_FIELD, "2.50");

        dialog.radioButton(PageSetupDialog.A4_RADIO).click();
        app.robot().waitForIdle();

        dialog.textBox(PageSetupDialog.LEFT_MARGIN_FIELD).requireText("0.88 in");
        dialog.textBox(PageSetupDialog.RIGHT_MARGIN_FIELD).requireText("2.38 in");
        dialog.label(PageSetupDialog.LINE_WIDTH_LABEL).requireText(lineWidthText(LEAST_LINE_WIDTH_INCHES));

        dialogs.pressOk(dialog);
        dialogs.assertNoAlertShows("the margins are accepted");
        assertThat(dialogs.isShowing(dialog)).as("the dialog is open").isFalse();
    }

    @Test
    void testALargerLeftMarginMovesTheStaffRightAndShortensIt() {
        newDefaultSong();
        var before = score.lineBoundsInView(ScoreDriver.FIRST_LINE);

        var dialog = openFromMenu();
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "1.50");
        dialogs.pressOk(dialog);

        var after = score.lineBoundsInView(ScoreDriver.FIRST_LINE);
        assertThat(after.x).as("the left edge of the staff").isGreaterThan(before.x);
        assertThat(after.width).as("the length of the staff").isLessThan(before.width);
    }

    @Test
    void testATooSmallBottomMarginKeepsTheDialogOpenUntilCancel() {
        newDefaultSong();
        var setup = pageSetup();
        var cleanTitle = undo.cleanTitle();
        var dialog = openFromMenu();
        var bottom = dialog.textBox(PageSetupDialog.BOTTOM_MARGIN_FIELD);
        enter(dialog, PageSetupDialog.BOTTOM_MARGIN_FIELD, "0.5");

        dialogs.pressOk(dialog);
        dismissBottomMarginAlert(dialogs.awaitAlert());

        assertThat(dialogs.isShowing(dialog)).as("the dialog is open").isTrue();
        assertThat(AppDriver.readOnEventThread(bottom.target()::isFocusOwner)).as("the field has the focus").isTrue();

        dismissBottomMarginAlert(dialogs.awaitAlert(
            () -> dialogs.dispatchKey(bottom.target(), KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0))));

        dialogs.pressCancel(dialog);
        dialogs.assertNoAlertShows("Cancel shows no alert");
        assertThat(dialogs.isShowing(dialog)).as("the dialog is open").isFalse();
        assertThat(pageSetup()).as("the page setup").isEqualTo(setup);
        undo.assertUnmodified(cleanTitle, "after Cancel");
    }

    @Test
    void testFacingPagesRenamesTheSideMarginsAndEnablesTheFirstPageChoice() {
        newDefaultSong();
        var dialog = openFromMenu();
        dialog.checkBox(PageSetupDialog.FIRST_PAGE_LEFT_CHECK).requireDisabled();

        dialog.checkBox(PageSetupDialog.FACING_PAGES_CHECK).click();
        app.robot().waitForIdle();

        assertThat(labelOf(dialog, PageSetupDialog.LEFT_MARGIN_FIELD))
            .isEqualTo(Strings.DIALOG_PAGE_SETUP_INSIDE.get());
        assertThat(labelOf(dialog, PageSetupDialog.RIGHT_MARGIN_FIELD))
            .isEqualTo(Strings.DIALOG_PAGE_SETUP_OUTSIDE.get());
        dialog.checkBox(PageSetupDialog.FIRST_PAGE_LEFT_CHECK).requireEnabled();
        dialogs.pressCancel(dialog);
    }

    @Test
    void testASideMarginThatLeavesTooShortALineShowsTheAlertOfTheLineAndKeepsTheFocus() {
        newDefaultSong();
        var dialog = openFromMenu();
        var left = dialog.textBox(PageSetupDialog.LEFT_MARGIN_FIELD);
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "4.5");

        dismissLineAlert(dialogs.awaitAlert(
            () -> dialogs.dispatchKey(left.target(), KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0))));

        left.requireText("4.5");
        assertThat(AppDriver.readOnEventThread(left.target()::isFocusOwner)).as("the field has the focus").isTrue();
        dialog.label(PageSetupDialog.LINE_WIDTH_LABEL).requireText(lineWidthText(DEFAULT_LINE_WIDTH_INCHES));

        dialogs.pressOk(dialog);
        dismissLineAlert(dialogs.awaitAlert());

        assertThat(dialogs.isShowing(dialog)).as("the dialog is open").isTrue();
        dialogs.pressCancel(dialog);
        dialogs.assertNoAlertShows("Cancel shows no alert");
    }

    @Test
    void testOkOnAnUntouchedDialogWithUnroundedMarginsLeavesTheSongUnmodified() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var setup = pageSetup();
        var cleanTitle = undo.cleanTitle();
        var left = setup.margins().left();
        var leftHundredths = DocumentScale.ssToInches(left) * HUNDREDTHS_PER_INCH;
        assertThat(Math.abs(leftHundredths - Math.rint(leftHundredths)))
            .as("the distance of the margin from a whole hundredth of an inch")
            .isGreaterThan(ROUNDING);

        dialogs.pressOk(openFromMenu());

        assertThat(pageSetup()).as("the page setup").isEqualTo(setup);
        undo.assertUnmodified(cleanTitle, "after OK");
    }

    @Test
    void testMarginsThatMakeALineTooShortForItsNotesAreAcceptedAndTheStaffIsDrawnAsOverflow() {
        score.loadFixture(SongFixture.FULL_LINE);
        var dialog = openFromMenu();
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "1.75");
        enter(dialog, PageSetupDialog.RIGHT_MARGIN_FIELD, "1.75");

        dialogs.pressOk(dialog);
        dialogs.dismissOverflowWarning();

        assertThat(dialogs.isShowing(dialog)).as("the dialog is open").isFalse();
        var lineComponent = AppDriver.readOnEventThread(() -> {
            var scoreView = ScoreDriver.scoreView();

            return scoreView.requireLineComponent(scoreView.getSong().getLine(ScoreDriver.FIRST_LINE));
        });
        var image = PixelCapture.capture(lineComponent);
        var overflowColor = AppDriver.readOnEventThread(FlatLafKey.SCORE_OVERFLOW_COLOR::get);
        assertThat(PixelCapture.containsColor(
            image, new Rectangle(image.getWidth(), image.getHeight()), overflowColor))
            .as("the staff is drawn in the overflow color")
            .isTrue();
    }

    @Test
    void testTheLineWidthChangesOnlyWhenTheFocusLeavesASideField() {
        newDefaultSong();
        var dialog = openFromMenu();
        var lineWidth = dialog.label(PageSetupDialog.LINE_WIDTH_LABEL);

        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "1.00 i");
        lineWidth.requireText(lineWidthText(DEFAULT_LINE_WIDTH_INCHES));

        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, "1.00");
        lineWidth.requireText(lineWidthText(DEFAULT_LINE_WIDTH_INCHES));

        enter(dialog, PageSetupDialog.RIGHT_MARGIN_FIELD, "2.50");
        lineWidth.requireText(lineWidthText(7.0));

        dialog.textBox(PageSetupDialog.TOP_MARGIN_FIELD).click();
        app.pause();
        lineWidth.requireText(lineWidthText(LEAST_LINE_WIDTH_INCHES));
        dialogs.pressCancel(dialog);
    }

    @Test
    void testFacingPagesMirrorTheStaffAndTheFooterOfTwoPages() {
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.SHOW_COPYRIGHT, true);
            Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, true);
        });
        score.loadFixture(SongFixture.TWO_PAGES);

        var dialog = openFromMenu();
        dialog.checkBox(PageSetupDialog.FACING_PAGES_CHECK).click();
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, String.valueOf(INSIDE_INCHES));
        enter(dialog, PageSetupDialog.RIGHT_MARGIN_FIELD, String.valueOf(OUTSIDE_INCHES));
        dialogs.pressOk(dialog);
        var insideLessOutside = viewPx(INSIDE_INCHES - OUTSIDE_INCHES);

        assertThat(isNumberAtRight(FIRST_PAGE)).as("page 1 has its number at the right").isTrue();
        assertThat(isNumberAtRight(SECOND_PAGE)).as("page 2 has its number at the right").isFalse();
        assertThat(staffShiftToTheSecondPage()).as("the shift of the staff")
            .isCloseTo(-insideLessOutside, within(MARGIN_TOLERANCE_VIEW_PX));

        var secondDialog = openFromMenu();
        secondDialog.checkBox(PageSetupDialog.FIRST_PAGE_LEFT_CHECK).click();
        dialogs.pressOk(secondDialog);

        assertThat(isNumberAtRight(FIRST_PAGE)).as("page 1 has its number at the right").isFalse();
        assertThat(isNumberAtRight(SECOND_PAGE)).as("page 2 has its number at the right").isTrue();
        assertThat(staffShiftToTheSecondPage()).as("the shift of the staff")
            .isCloseTo(insideLessOutside, within(MARGIN_TOLERANCE_VIEW_PX));
    }

    @Test
    void testFacingPagesPutTheInsideMarginAtTheLeftOfASongOfOnePage() {
        newDefaultSong();
        var before = score.lineBoundsInView(ScoreDriver.FIRST_LINE);

        var dialog = openFromMenu();
        dialog.checkBox(PageSetupDialog.FACING_PAGES_CHECK).click();
        enter(dialog, PageSetupDialog.LEFT_MARGIN_FIELD, String.valueOf(INSIDE_INCHES));
        dialogs.pressOk(dialog);

        // The default side margins are both the outside margin.
        assertThat(score.lineBoundsInView(ScoreDriver.FIRST_LINE).x - before.x).as("the shift of the staff")
            .isCloseTo(viewPx(INSIDE_INCHES - OUTSIDE_INCHES), within(MARGIN_TOLERANCE_VIEW_PX));
    }

    /** A song with the default page setup, which the songs that the score driver starts do not have. */
    private void newDefaultSong() {
        score.newSong();
        app.clickMenuItem(AppDriver.actions().newAction);
    }

    private DialogFixture openFromMenu() {
        return dialogs.awaitDialogFromMenu(AppDriver.actions().pageSetupAction, PageSetupDialog.class);
    }

    private void enter(DialogFixture dialog, String fieldName, String text) {
        dialogs.enterText(dialog.textBox(fieldName), text);
    }

    private PageSetup pageSetup() {
        return AppDriver.readOnEventThread(() -> score.song().getPageSetup());
    }

    private static String labelOf(DialogFixture dialog, String fieldName) {
        var field = dialog.textBox(fieldName).target();

        // setLabelFor records the label on the component under this key.
        return AppDriver.readOnEventThread(() -> ((JLabel) field.getClientProperty("labeledBy")).getText());
    }

    private static String lineWidthText(double inches) {
        return Strings.DIALOG_PAGE_SETUP_LINE_WIDTH.format(inches, Strings.DIALOG_PAGE_SETUP_UNIT_INCHES.get());
    }

    private static void assertShowsTheDefaultMargins(DialogFixture dialog) {
        dialog.textBox(PageSetupDialog.TOP_MARGIN_FIELD).requireText("0.5 in");
        dialog.textBox(PageSetupDialog.BOTTOM_MARGIN_FIELD).requireText("0.75 in");
        dialog.textBox(PageSetupDialog.LEFT_MARGIN_FIELD).requireText("0.5 in");
        dialog.textBox(PageSetupDialog.RIGHT_MARGIN_FIELD).requireText("0.5 in");
    }

    private static void assertShowsTheDefaultSetup(DialogFixture dialog) {
        dialog.radioButton(PageSetupDialog.LETTER_RADIO).requireSelected();
        dialog.checkBox(PageSetupDialog.FACING_PAGES_CHECK).requireNotSelected();
        assertShowsTheDefaultMargins(dialog);
    }

    private void dismissBottomMarginAlert(JOptionPaneFixture alert) {
        dismissAlert(alert, Strings.ALERT_PAGE_SETUP_MARGIN_BOTTOM.format(
            SHOWN_LEAST_BOTTOM_INCHES, Strings.DIALOG_PAGE_SETUP_UNIT_INCHES.get()));
    }

    private void dismissLineAlert(JOptionPaneFixture alert) {
        dismissAlert(alert, Strings.ALERT_PAGE_SETUP_LINE_TOO_SHORT.format(
            LEAST_LINE_WIDTH_INCHES, Strings.DIALOG_PAGE_SETUP_UNIT_INCHES.get()));
    }

    private void dismissAlert(JOptionPaneFixture alert, String expectedMessage) {
        assertThat(dialogs.messageOf(alert)).isEqualTo(expectedMessage);
        dialogs.dismissAlert(alert);
        app.pause();
    }

    private static int viewPx(double inches) {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView()
            .getViewScale()
            .toViewPx(DocumentScale.inchesToSs(inches))
            .positionPx());
    }

    /**
     * @return whether the number, and not the copyright line, is at the right end of the footer row,
     *     having checked that the number is at the outside margin and the copyright line at the inside one
     */
    private static boolean isNumberAtRight(int pageIndex) {
        var row = ScoreDriver.footerRow(pageIndex);
        var ink = ScoreDriver.footerInk(row);
        var stripWidth = viewPx(FOOTER_SIDE_STRIP_INCHES);
        var leftInk = ScoreDriver.footerInk(new Rectangle(ink.x, row.y, stripWidth, row.height));
        var rightInk = ScoreDriver.footerInk(
            new Rectangle(ink.x + ink.width - stripWidth, row.y, stripWidth, row.height));

        // The copyright line fills most of the strip at its end, and a number a small part of it.
        var isLeftFull = leftInk.width > stripWidth / 2;
        var isRightFull = rightInk.width > stripWidth / 2;
        assertThat(isLeftFull).as("the copyright line is at exactly one end").isNotEqualTo(isRightFull);

        var page = ScoreDriver.pageBounds(pageIndex);
        assertThat(ink.x - page.x).as("the left end of the footer row")
            .isCloseTo(viewPx(isLeftFull ? INSIDE_INCHES : OUTSIDE_INCHES), within(MARGIN_TOLERANCE_VIEW_PX));
        assertThat(page.x + page.width - ink.x - ink.width).as("the right end of the footer row")
            .isCloseTo(viewPx(isLeftFull ? OUTSIDE_INCHES : INSIDE_INCHES), within(MARGIN_TOLERANCE_VIEW_PX));

        return isLeftFull;
    }

    /** How far the staff of the second page is to the right of that of the first, in view pixels. */
    private int staffShiftToTheSecondPage() {
        var first = score.lineBoundsInView(ScoreDriver.FIRST_LINE);
        var secondPageLine = score.lineBoundsInView(ScoreDriver.firstLineOn(SECOND_PAGE));

        return secondPageLine.x - first.x;
    }
}
