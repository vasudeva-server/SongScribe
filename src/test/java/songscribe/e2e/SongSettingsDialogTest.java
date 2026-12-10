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
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.JComponent;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.MouseButton;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.PartialDate;
import songscribe.dom.SongAttribution;
import songscribe.dom.SongMetadata;
import songscribe.font.DocumentFonts;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Song Settings dialog's paths: the Title tab's live previews, its normalization on leaving a
 * field and its font Choose and Reset; the Attribution tab's date row; OK and Cancel over both tabs; the
 * guard on a blank title; what a reopening shows and where; and the double-click on a title that
 * opens the dialog on that title's field.
 * <p>
 * The fixture is numbered, carries lyrics and has no subtitle.
 */
class SongSettingsDialogTest extends E2ETest {

    private static final String FIXTURE = "long-last-syllable";

    /** Padded, with straight quotes that the title's normalization turns curly. */
    private static final String TYPED_TITLE = "  Rock \"n\" roll  ";

    private static final String TYPED_NUMBER = "7";

    /** Padded, with straight quotes that the subtitle's normalization turns curly. */
    private static final String TYPED_SUBTITLE = "  a \"song\" of hope  ";

    private static final String TYPED_PLACE = "New York";

    /** A year inside the range the year field accepts. */
    private static final String TYPED_YEAR = "1990";

    /** March: the month combo lists "no month" first, then the months in order. */
    private static final int MONTH = 3;

    /** The day combo lists "no day" first, then the days in order. */
    private static final int DAY = 14;

    /** The index of "no month" and of "no day" in their combos. */
    private static final int NO_CHOICE_INDEX = 0;

    private static final String EMPTY = "";

    /** The first row of the font chooser's size list: its smallest size, unlike the fixture's title size. */
    private static final int SMALLEST_SIZE_INDEX = 0;

    private static final int MOVE_OFFSET_PX = 40;

    private static final int FOCUS_TIMEOUT_MS = 5_000;

    @Test
    void testTheTitleTabPreviewsAndNormalizesAndOkCommitsBothTabs() {
        loadFixture(FIXTURE);
        var scoreTitle = capture(titleComponent());
        var dialog = openFromMenu();

        dialog.button(SongSettingsDialog.TAKE_BUTTON).requireEnabled();
        var initialTitle = dialog.textBox(SongSettingsDialog.TITLE_FIELD).text();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        dialog.button(SongSettingsDialog.TAKE_BUTTON).click();
        pause();
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("Take fills the title from the lyrics")
            .isNotEqualTo(initialTitle);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Take");

        replaceText(dialog, SongSettingsDialog.NUMBER_FIELD, TYPED_NUMBER);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "while the number is typed");

        var normalizedTitle = SongMetadata.normalizeTitle(TYPED_TITLE);
        assertThat(normalizedTitle).as("the typed title carries a typographic substitution").isNotEqualTo(TYPED_TITLE.strip());
        replaceText(dialog, SongSettingsDialog.TITLE_FIELD, TYPED_TITLE);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "while the title is typed");

        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("leaving the title field normalizes it and strips its padding")
            .isEqualTo(normalizedTitle);
        assertThat(samePixels(preview, capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW)))
            .as("the preview showed the normalized title while the raw one was typed")
            .isTrue();

        requireTitleFontChoosesAndResets(dialog);
        requireSubtitleCollapsesAndExpands(dialog);

        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        requireDateCombosFollowTheYearAndMonth(dialog);
        replaceText(dialog, SongSettingsDialog.PLACE_FIELD, TYPED_PLACE);
        clickOn(dialog, SongSettingsDialog.MUSIC_YEAR_FIELD);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        var metadata = metadata();
        assertThat(metadata.title()).as("OK commits the title").isEqualTo(normalizedTitle);
        assertThat(metadata.number()).as("OK commits the number").isEqualTo(TYPED_NUMBER);
        assertThat(metadata.subtitle()).as("OK commits the subtitle").isEqualTo(SongMetadata.normalizeSubtitle(TYPED_SUBTITLE));
        assertThat(metadata.place()).as("OK commits the place").isEqualTo(SongAttribution.normalizePlace(TYPED_PLACE));
        assertThat(metadata.date()).as("OK commits the date").isEqualTo(PartialDate.of(TYPED_YEAR, MONTH, DAY));
        assertThat(samePixels(scoreTitle, capture(titleComponent()))).as("the score shows the committed title").isFalse();
    }

    @Test
    void testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert() {
        loadFixture(FIXTURE);
        var dialog = openFromMenu();
        var title = dialog.textBox(SongSettingsDialog.TITLE_FIELD).text();

        replaceText(dialog, SongSettingsDialog.TITLE_FIELD, EMPTY);
        button(dialog, Strings.get(Strings.DIALOG_BUTTON_OK)).requireDisabled();

        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);
        awaitAlert().okButton().click();
        robot.waitForIdle();
        pause();

        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("leaving a blank title restores the title")
            .isEqualTo(title);
        button(dialog, Strings.get(Strings.DIALOG_BUTTON_OK)).requireEnabled();

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testCancelDiscardsBothTabsAndAReopeningShowsTheSongWhereTheDialogWasLeft() {
        resetSong();
        var before = metadata();
        var dialog = openFromMenu();

        dialog.button(SongSettingsDialog.TAKE_BUTTON).requireDisabled();
        replaceText(dialog, SongSettingsDialog.TITLE_FIELD, TYPED_TITLE);
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        replaceText(dialog, SongSettingsDialog.PLACE_FIELD, TYPED_PLACE);

        var location = dialog.target().getLocation();
        dialog.moveTo(new Point(location.x + MOVE_OFFSET_PX, location.y + MOVE_OFFSET_PX));
        robot.waitForIdle();
        var leftAt = dialog.target().getLocation();

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        assertThat(metadata()).as("Cancel discards the edits on both tabs").isEqualTo(before);

        dialog = openFromMenu();
        assertThat(dialog.target().getLocation()).as("the dialog reopens where it was closed").isEqualTo(leftAt);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("the reopened dialog shows the song's title")
            .isEqualTo(before.title());
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        assertThat(dialog.textBox(SongSettingsDialog.PLACE_FIELD).text())
            .as("the reopened dialog shows the song's place")
            .isEqualTo(before.place());

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testDoubleClickingATitleOpensTheTitleTabWithTheCaretInThatTitlesField() {
        loadFixture(FIXTURE);
        var dialog = openFromMenu();
        replaceText(dialog, SongSettingsDialog.SUBTITLE_FIELD, TYPED_SUBTITLE);
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
        enterSelectMode();

        requireDoubleClickOpensOn(titleComponent(), SongSettingsDialog.TITLE_FIELD);
        requireDoubleClickOpensOn(subtitleComponent(), SongSettingsDialog.SUBTITLE_FIELD);
    }

    private void requireTitleFontChoosesAndResets(DialogFixture dialog) {
        var label = dialog.label(SongSettingsDialog.TITLE_FONT_LABEL);
        var fixtureDescription = label.text();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        dialog.button(SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON).click();
        var fontDialog = awaitDialog(FontDialog.class);
        fontDialog.list(FontDialog.SIZE_LIST).selectItem(SMALLEST_SIZE_INDEX);
        pressButton(fontDialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        assertThat(label.text()).as("Choose shows the chosen title font").isNotEqualTo(fixtureDescription);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Choose");

        var defaultDescription = FontDescription.full(DocumentFonts.defaultFonts().getFont(FontKey.TITLE));
        assertThat(label.text()).as("the chosen title font is not the default").isNotEqualTo(defaultDescription);

        dialog.button(SongSettingsDialog.TITLE_FONT_RESET_BUTTON).click();
        pause();

        assertThat(label.text()).as("Reset shows the default title font").isEqualTo(defaultDescription);
        requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Reset");
    }

    private void requireSubtitleCollapsesAndExpands(DialogFixture dialog) {
        assertThat(previewHeight(dialog)).as("the fixture has no subtitle, so its preview is collapsed").isZero();
        var windowHeight = dialog.target().getHeight();

        replaceText(dialog, SongSettingsDialog.SUBTITLE_FIELD, TYPED_SUBTITLE);
        assertThat(previewHeight(dialog)).as("typing a subtitle expands its preview").isPositive();
        assertThat(dialog.target().getHeight()).as("the tab has room for the subtitle, so the window keeps its height")
            .isEqualTo(windowHeight);

        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);
        assertThat(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD).text())
            .as("leaving the subtitle field normalizes it")
            .isEqualTo(SongMetadata.normalizeSubtitle(TYPED_SUBTITLE));

        replaceText(dialog, SongSettingsDialog.SUBTITLE_FIELD, EMPTY);
        assertThat(previewHeight(dialog)).as("emptying the subtitle collapses its preview").isZero();
        assertThat(dialog.target().getHeight()).as("collapsing it leaves the window's height alone")
            .isEqualTo(windowHeight);

        replaceText(dialog, SongSettingsDialog.SUBTITLE_FIELD, TYPED_SUBTITLE);
        assertThat(dialog.target().getHeight()).as("expanding it again leaves the window's height alone")
            .isEqualTo(windowHeight);
    }

    private void requireDateCombosFollowTheYearAndMonth(DialogFixture dialog) {
        var month = dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO);
        var day = dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO);

        commitYear(dialog, EMPTY);
        month.requireDisabled();
        day.requireDisabled();
        var preview = capturePreview(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW);

        commitYear(dialog, TYPED_YEAR);
        month.requireEnabled();
        day.requireDisabled();
        preview = requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the year");

        month.selectItem(MONTH);
        pause();
        day.requireEnabled();
        preview = requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the month");

        day.selectItem(DAY);
        pause();
        requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the day");

        commitYear(dialog, EMPTY);
        month.requireDisabled().requireSelection(NO_CHOICE_INDEX);
        day.requireDisabled().requireSelection(NO_CHOICE_INDEX);

        commitYear(dialog, TYPED_YEAR);
        month.selectItem(MONTH);
        day.selectItem(DAY);
        pause();
    }

    /** The year field commits when it loses focus. */
    private void commitYear(DialogFixture dialog, String year) {
        replaceText(dialog, SongSettingsDialog.MUSIC_YEAR_FIELD, year);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
    }

    private void requireDoubleClickOpensOn(Component scoreTitle, String fieldName) {
        robot.click(scoreTitle, MouseButton.LEFT_BUTTON, DOUBLE_CLICK);
        var dialog = awaitDialog(SongSettingsDialog.class);

        dialog.list(BaseDialog.TAB_LIST).requireSelection(Strings.get(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE));
        Pause.pause(new Condition("the caret moves to " + fieldName) {
            @Override
            public boolean test() {
                return fieldName.equals(focusOwnerName());
            }
        }, Timeout.timeout(FOCUS_TIMEOUT_MS));

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    private static @Nullable String focusOwnerName() {
        return GuiActionRunner.execute(() -> {
            var owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            return owner == null ? null : owner.getName();
        });
    }

    private DialogFixture openFromMenu() {
        var item = Objects.requireNonNull(GuiActionRunner.execute(
            () -> findMenuItemForAction(null, Actions.SONG_SETTINGS_ACTION)));

        return awaitDialog(item::doClick, SongSettingsDialog.class);
    }

    /**
     * Focuses the field with a click and replaces its text with key events, which the focus
     * manager delivers to the field as the focus owner.
     */
    private void replaceText(DialogFixture dialog, String fieldName, String text) {
        var field = dialog.textBox(fieldName).target();
        clickOn(dialog, fieldName);
        GuiActionRunner.execute(field::selectAll);

        if (text.isEmpty()) {
            dispatchKey(field, KeyEvent.VK_BACK_SPACE);
        }

        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> field.dispatchEvent(new KeyEvent(
                field, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character)));
        }

        pause();
    }

    private static void dispatchKey(JTextComponent field, int keyCode) {
        GuiActionRunner.execute(() -> {
            var now = System.currentTimeMillis();
            field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_PRESSED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
            field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_RELEASED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        });
    }

    private void clickOn(DialogFixture dialog, String name) {
        robot.click(namedComponent(dialog, name));
        pause();
    }

    private JComponent namedComponent(DialogFixture dialog, String name) {
        return robot.finder().findByName(dialog.target(), name, JComponent.class, true);
    }

    private BufferedImage capturePreview(DialogFixture dialog, String previewName) {
        return capture(namedComponent(dialog, previewName));
    }

    /** Asserts that the preview differs from {@code before}, and answers it as it is now. */
    private BufferedImage requirePreviewChanged(
        DialogFixture dialog, String previewName, BufferedImage before, String when
    ) {
        var after = capturePreview(dialog, previewName);
        assertThat(samePixels(before, after)).as(previewName + " changes " + when).isFalse();

        return after;
    }

    private int previewHeight(DialogFixture dialog) {
        var preview = robot.finder().findByName(dialog.target(), SongSettingsDialog.SUBTITLE_PREVIEW, JComponent.class, false);

        return Objects.requireNonNull(GuiActionRunner.execute(preview::getHeight));
    }

    private SongMetadata metadata() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getMetadata()));
    }

    private Component titleComponent() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> scoreView().getMainPanel().getTitleComponent()));
    }

    private Component subtitleComponent() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> scoreView().getMainPanel().getSubtitleComponent()));
    }
}
