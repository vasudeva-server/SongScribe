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
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.Strings;
import songscribe.dom.Attribution;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;
import songscribe.dom.SongMetadata;
import songscribe.font.DocumentFonts;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.ui.action.Actions;
import songscribe.ui.action.NewAction;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Song Settings dialog's paths: the Title tab's live previews, its normalization on leaving a
 * field and its font Choose and Reset; the Attribution tab's date row, and the years that it takes
 * from the composer and the lyricist; OK and Cancel over both tabs; a title font in the score through
 * OK, Undo and File &gt; New; the guard on a blank title; what a reopening shows and where; and the
 * double-click on a title that opens the dialog on that title's field.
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

    private static final String ANOTHER_PERSON = "Rabindranath Tagore";

    /** A year that any person but Sri Chinmoy may have. */
    private static final String YEAR_OF_ANOTHER_PERSON = String.valueOf(PersonYears.SRI_CHINMOY.lastYear() + 1);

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
        var dialog = openSongSettings();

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
        assertThat(metadata.attribution().place()).as("OK commits the place").isEqualTo(Attribution.normalizePlace(TYPED_PLACE));
        assertThat(metadata.attribution().date()).as("OK commits the date").isEqualTo(new PartialDate.YearMonthDay(
            LocalDate.of(Integer.parseInt(TYPED_YEAR), MONTH, DAY)));
        assertThat(samePixels(scoreTitle, capture(titleComponent()))).as("the score shows the committed title").isFalse();
    }

    @Test
    void testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert() {
        loadFixture(FIXTURE);
        var dialog = openSongSettings();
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
        var dialog = openSongSettings();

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

        dialog = openSongSettings();
        assertThat(dialog.target().getLocation()).as("the dialog reopens where it was closed").isEqualTo(leftAt);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("the reopened dialog shows the song's title")
            .isEqualTo(before.title());
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        assertThat(dialog.textBox(SongSettingsDialog.PLACE_FIELD).text())
            .as("the reopened dialog shows the song's place")
            .isEqualTo(before.attribution().place());

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testDoubleClickingATitleOpensTheTitleTabWithTheCaretInThatTitlesField() {
        loadFixture(FIXTURE);
        var dialog = openSongSettings();
        replaceText(dialog, SongSettingsDialog.SUBTITLE_FIELD, TYPED_SUBTITLE);
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
        enterSelectMode();

        requireDoubleClickOpensOn(titleComponent(), SongSettingsDialog.TITLE_FIELD);
        requireDoubleClickOpensOn(subtitleComponent(), SongSettingsDialog.SUBTITLE_FIELD);
    }

    private enum OkGesture {
        CLICK,
        ENTER
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(OkGesture.class)
    void testOkOnAComposerWhoseYearsExcludeTheDateClearsItWithAWarningAndTheNextOkCommits(OkGesture gesture) {
        resetSong();
        var dialog = openOnASongByAnotherPerson();
        replaceText(dialog, SongSettingsDialog.COMPOSER_FIELD, Attribution.SRI_CHINMOY);

        switch (gesture) {
            case CLICK -> {
                button(dialog, Strings.get(Strings.DIALOG_BUTTON_OK)).click();
                dismissDateClearedWarning();
            }
            case ENTER -> {
                var composer = dialog.textBox(SongSettingsDialog.COMPOSER_FIELD).target();
                awaitAlert(() -> dispatchKey(composer, KeyEvent.VK_ENTER));
                dismissDateClearedWarning();
            }
        }

        assertThat(dialog.target().isShowing()).as("the warning leaves the dialog open").isTrue();
        requireNoMusicDate(dialog);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        assertThat(dialog.target().isShowing()).as("the next OK closes the dialog").isFalse();
        var attribution = metadata().attribution();
        assertThat(attribution.composer()).as("it commits the composer").isEqualTo(Attribution.SRI_CHINMOY);
        assertThat(attribution.date()).as("it commits no date").isEqualTo(PartialDate.EmptyDate.INSTANCE);
    }

    @Test
    void testLeavingANameWhoseYearsExcludeTheDateClearsThatDateWithAWarningAndMovesTheFocus() {
        resetSong();
        var dialog = openOnASongByAnotherPerson();
        var composer = dialog.textBox(SongSettingsDialog.COMPOSER_FIELD).target();

        replaceText(dialog, SongSettingsDialog.COMPOSER_FIELD, Attribution.SRI_CHINMOY);
        awaitAlert(() -> dispatchKey(composer, KeyEvent.VK_TAB));
        dismissDateClearedWarning();

        requireNoMusicDate(dialog);
        Pause.pause(new Condition("Tab moves the focus out of the composer field") {
            @Override
            public boolean test() {
                var owner = focusOwner();
                return owner != null && owner != composer;
            }
        }, Timeout.timeout(FOCUS_TIMEOUT_MS));

        replaceText(dialog, SongSettingsDialog.LYRICIST_FIELD, ANOTHER_PERSON);
        clickOn(dialog, SongSettingsDialog.DIFFERENT_DATE_CHECK);
        commitYear(dialog, SongSettingsDialog.WORDS_YEAR_FIELD, YEAR_OF_ANOTHER_PERSON);
        assertThat(showingAlerts()).as("the words take the years of the lyricist, not of the composer").isEmpty();

        replaceText(dialog, SongSettingsDialog.LYRICIST_FIELD, EMPTY);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
        dismissDateClearedWarning();

        dialog.textBox(SongSettingsDialog.WORDS_YEAR_FIELD).requireEmpty();
        assertThat(dialog.textBox(SongSettingsDialog.LYRICIST_FIELD).text())
            .as("a blank lyricist takes the composer")
            .isEqualTo(Attribution.SRI_CHINMOY);
        awaitFocusOn(SongSettingsDialog.PLACE_FIELD);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing() {
        resetSong();
        var before = metadata();
        var dialog = openOnASongByAnotherPerson();
        replaceText(dialog, SongSettingsDialog.COMPOSER_FIELD, Attribution.SRI_CHINMOY);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));

        assertThat(showingAlerts()).as("Cancel warns of nothing").isEmpty();
        assertThat(dialog.target().isShowing()).as("Cancel closes the dialog").isFalse();
        assertThat(metadata()).as("Cancel changes nothing").isEqualTo(before);
    }

    @Test
    void testATypedYearOutsideTheYearsOfTheComposerWarnsAndKeepsTheFocus() {
        resetSong();
        assertThat(metadata().attribution().composer()).as("a new song is by Sri Chinmoy")
            .isEqualTo(Attribution.SRI_CHINMOY);
        var dialog = openSongSettings();
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);

        commitYear(dialog, YEAR_OF_ANOTHER_PERSON);
        awaitAlert().requireTitle(Strings.get(Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE)).okButton().click();
        robot.waitForIdle();
        pause();

        awaitFocusOn(SongSettingsDialog.MUSIC_YEAR_FIELD);
        dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD).requireText(YEAR_OF_ANOTHER_PERSON);
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).requireDisabled();

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testATitleFontReachesTheScoreOnOkAndLeavesItOnOneUndoAndOnNew() {
        loadFixture(FIXTURE);
        var cleanTitle = title();
        assertUnmodified(cleanTitle, "the loaded fixture");
        var fixtureFont = titleComponentFont();
        assertThat(fixtureFont).as("the fixture has a title font of its own")
            .isNotEqualTo(DocumentFonts.defaultFonts().getTitleFont());
        var fixtureTitle = capture(titleComponent());

        var dialog = openSongSettings();
        replaceText(dialog, SongSettingsDialog.TITLE_FIELD, TYPED_TITLE);
        chooseSmallestTitleFont(dialog);
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        assertThat(titleComponentFont()).as("OK puts the chosen font in the score").isNotEqualTo(fixtureFont);

        assertOneUndoStep(Strings.ACTION_EDIT_OP_SONG_SETTINGS, cleanTitle);
        assertThat(titleComponentFont()).as("the same Undo restores the font in the score").isEqualTo(fixtureFont);
        assertThat(samePixels(fixtureTitle, capture(titleComponent())))
            .as("the score draws the title as it did before the edit")
            .isTrue();

        clickAction(Actions.REDO_ACTION);
        assertThat(titleComponentFont()).as("Redo puts the chosen font in the score again").isNotEqualTo(fixtureFont);
        clickAction(Actions.UNDO_ACTION);

        clickMenuItem("File > New", item -> item.getAction() instanceof NewAction);
        assertThat(titleComponentFont()).as("a new song has the default title font")
            .isEqualTo(DocumentFonts.defaultFonts().getTitleFont());
    }

    /**
     * Opens the dialog on its Attribution tab, and gives the music another composer and a full
     * date that Sri Chinmoy cannot have.
     */
    private DialogFixture openOnASongByAnotherPerson() {
        var dialog = openSongSettings();
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        replaceText(dialog, SongSettingsDialog.COMPOSER_FIELD, ANOTHER_PERSON);
        commitYear(dialog, YEAR_OF_ANOTHER_PERSON);
        assertThat(showingAlerts()).as("another person may have the year").isEmpty();
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).selectItem(MONTH);
        dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO).selectItem(DAY);
        pause();

        return dialog;
    }

    private void dismissDateClearedWarning() {
        awaitAlert().requireTitle(Strings.get(Strings.ALERT_TITLE_DATE_CLEARED)).okButton().click();
        robot.waitForIdle();
        pause();
        assertThat(showingAlerts()).as("one warning shows").isEmpty();
    }

    private static void requireNoMusicDate(DialogFixture dialog) {
        dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD).requireEmpty();
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).requireDisabled().requireSelection(NO_CHOICE_INDEX);
        dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO).requireDisabled().requireSelection(NO_CHOICE_INDEX);
    }

    private void chooseSmallestTitleFont(DialogFixture dialog) {
        dialog.button(SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON).click();
        var fontDialog = awaitDialog(FontDialog.class);
        fontDialog.list(FontDialog.SIZE_LIST).selectItem(SMALLEST_SIZE_INDEX);
        pressButton(fontDialog, Strings.get(Strings.DIALOG_BUTTON_OK));
    }

    private Font titleComponentFont() {
        var titleComponent = titleComponent();

        return Objects.requireNonNull(GuiActionRunner.execute(titleComponent::getFont));
    }

    private void requireTitleFontChoosesAndResets(DialogFixture dialog) {
        var label = dialog.label(SongSettingsDialog.TITLE_FONT_LABEL);
        var fixtureDescription = label.text();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        chooseSmallestTitleFont(dialog);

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

        requireDaysFollowTheMonth(dialog);

        commitYear(dialog, EMPTY);
        month.requireDisabled().requireSelection(NO_CHOICE_INDEX);
        day.requireDisabled().requireSelection(NO_CHOICE_INDEX);

        commitYear(dialog, TYPED_YEAR);
        month.selectItem(MONTH);
        day.selectItem(DAY);
        pause();
    }

    private void requireDaysFollowTheMonth(DialogFixture dialog) {
        var month = dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO);
        var day = dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO);
        var daysInFebruary = YearMonth.of(Integer.parseInt(TYPED_YEAR), Month.FEBRUARY).lengthOfMonth();

        month.selectItem(Month.JANUARY.getValue());
        day.selectItem(Month.JANUARY.maxLength());
        month.selectItem(Month.FEBRUARY.getValue());
        pause();

        day.requireSelection(NO_CHOICE_INDEX);
        assertThat(day.contents()).as("February offers its own days after \"no day\"").hasSize(daysInFebruary + 1);

        day.selectItem(daysInFebruary);
        month.selectItem(Month.JANUARY.getValue());
        pause();
        day.requireSelection(daysInFebruary);
    }

    /** The year field commits when it loses focus. */
    private void commitYear(DialogFixture dialog, String year) {
        commitYear(dialog, SongSettingsDialog.MUSIC_YEAR_FIELD, year);
    }

    private void commitYear(DialogFixture dialog, String yearField, String year) {
        replaceText(dialog, yearField, year);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
    }

    private void requireDoubleClickOpensOn(Component scoreTitle, String fieldName) {
        robot.click(scoreTitle, MouseButton.LEFT_BUTTON, DOUBLE_CLICK);
        var dialog = awaitDialog(SongSettingsDialog.class);

        dialog.list(BaseDialog.TAB_LIST).requireSelection(Strings.get(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE));
        awaitFocusOn(fieldName);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    private static void awaitFocusOn(String fieldName) {
        Pause.pause(new Condition("the caret moves to " + fieldName) {
            @Override
            public boolean test() {
                return fieldName.equals(focusOwnerName());
            }
        }, Timeout.timeout(FOCUS_TIMEOUT_MS));
    }

    private static @Nullable String focusOwnerName() {
        var owner = focusOwner();

        return owner == null ? null : GuiActionRunner.execute(owner::getName);
    }

    private static @Nullable Component focusOwner() {
        return GuiActionRunner.execute(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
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
            GuiActionRunner.execute(() -> dispatchKey(field, KeyEvent.VK_BACK_SPACE));
        }

        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> field.dispatchEvent(new KeyEvent(
                field, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character)));
        }

        pause();
    }

    /** Call it on the event thread. */
    private static void dispatchKey(JTextComponent field, int keyCode) {
        var now = System.currentTimeMillis();
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_PRESSED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_RELEASED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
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
