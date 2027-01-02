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
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JTextComponentFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.dom.Attribution;
import songscribe.dom.CreditedName;
import songscribe.dom.LyricsSource;
import songscribe.dom.MusicSource;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongNumber;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.font.TextMeasurement;
import songscribe.hit.HitTarget;
import songscribe.layout.TextBlockKind;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.Appearance;
import songscribe.ui.FlatLafKey;
import songscribe.ui.Mode;
import songscribe.ui.UsableArea;
import songscribe.ui.ViewScale;
import songscribe.ui.action.NewAction;
import songscribe.ui.component.score.MeasuredTextPreview;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.DialogGeometry;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.NullGuards.assertNonNull;

/**
 * The Song Settings dialog's paths: the Title tab's live previews, its normalization on leaving a
 * field, its font Choose and Reset; the Reset of every font row, each of which commits the font of its
 * own role, where {@link FontKey#BANGLA} is the only role that has no row in the dialog; the Reset tab,
 * which resets that role also; the footer
 * preview and the footer of the score following the page number font; how the dialog and its preview take
 * the greatest size of a font, with no scroll bar for a footnote that wraps or for a title that wraps; the
 * sources of the footnotes preview, in a song with footnotes and in one with none, and the height of the
 * window for a short one and a long one; the
 * preview that is higher than the screen, which scrolls while OK stays on the screen; the search and size preview of the font dialog,
 * and another size alone on a title font that is not installed; Tab and
 * Shift+Tab out of a text area; the Attribution tab's date row, the years that it takes from the
 * composer and the lyricist, and the source of the music; OK and Cancel over both tabs, with one
 * click on Cancel when leaving a field resizes the dialog, and an OK that returns to a refused number
 * which lost the focus on another tab; a title font in the score through OK, Undo and File &gt; New; a title font that is not installed,
 * which keeps its stated name when the font dialog changes nothing; an OK that changes nothing and makes
 * no undo step; the guard on a blank title; what a reopening shows and where, and the size at which
 * the font dialog reopens; the command that an open dialog disables; the double-click on a title
 * that opens the dialog on that title's field; and the double-click on the attribution block above
 * the first line that opens the dialog on the Attribution tab, in select mode and in edit mode.
 */
class SongSettingsDialogTest extends E2ETest {

    /** The one syllable of {@link SongFixture#LONG_LAST_SYLLABLE}: the first word of a title keeps its case. */
    private static final String TAKEN_TITLE = "ing";

    /** Padded, with straight quotes that the title's normalization turns curly. */
    private static final String TYPED_TITLE = "  Rock \"n\" roll  ";

    private static final String TYPED_NUMBER = "7";

    private static final String NUMBER_OUT_OF_RANGE = String.valueOf(SongNumber.MAX + 1);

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
    private static final int YEAR_OF_ANOTHER_PERSON = PersonYears.SRI_CHINMOY.lastYear() + 1;

    private static final String YEAR_TEXT_OF_ANOTHER_PERSON = String.valueOf(YEAR_OF_ANOTHER_PERSON);

    /** The index of "no month" and of "no day" in their combos. */
    private static final int NO_CHOICE_INDEX = 0;

    private static final String EMPTY = "";

    /** Text that shows nothing, so a title of it alone is blank. */
    private static final String NO_BREAK_SPACE = "\u00A0";

    /** The first row of the font chooser's size list: its smallest size, unlike the title size of {@link SongFixture#LONG_LAST_SYLLABLE}. */
    private static final int SMALLEST_SIZE_INDEX = 0;

    private static final int MOVE_OFFSET_VIEW_PX = 40;

    /** Added to both sides of the font dialog, small enough for the result to stay on the screen. */
    private static final int RESIZE_OFFSET_VIEW_PX = 40;

    private static final int FOCUS_TIMEOUT_MS = 5_000;

    /** How far below a button's top edge a press lands, less than one line of the attribution. */
    private static final int PRESS_DEPTH_PX = 2;

    /** Two sizes that the font dialog's size list does not offer, so only the spinner takes them. */
    private static final List<Integer> SIZES_NOT_OFFERED = List.of(17, 19);

    private static final float FONT_SIZE_TOLERANCE = 0.01f;

    /** In the greatest size of the title, it fits on the line of {@link SongFixture#LONG_LAST_SYLLABLE}. */
    private static final String TITLE_OF_ONE_LINE = "Morning";

    /** In the greatest size of the title, it wraps there onto a second line. */
    private static final String TITLE_OF_TWO_LINES = "Morning light over the quiet river";

    private static final int SECOND_PAGE = 1;

    /** The footer row is cut into this many strips to hold the page number in its last one. */
    private static final int FOOTER_STRIPS_FOR_THE_NUMBER = 4;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private Map<String, DialogGeometry> storedDialogGeometries = Map.of();
    private boolean storedShowCopyright = false;

    @BeforeEach
    void rememberPreferences() {
        storedDialogGeometries = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.DIALOG_GEOMETRY));
        storedShowCopyright = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.SHOW_COPYRIGHT));
    }

    @AfterEach
    void restorePreferences() {
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.DIALOG_GEOMETRY, storedDialogGeometries);
            Prefs.put(PrefsKey.SHOW_COPYRIGHT, storedShowCopyright);
        });
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Mode.class)
    void testADoubleClickOnTheBlockOpensTheAttributionTab(Mode mode) {
        score.loadFixture(SongFixture.THREE_NOTES);

        Runnable enterMode = switch (mode) {
            case SELECT -> score::enterSelectMode;
            case EDIT -> score::enterEditMode;
        };
        enterMode.run();

        app.doubleClickAt(hitRegions.screenPointOf(ScoreDriver.FIRST_LINE, new HitTarget.Attribution()));

        var dialog = dialogs.awaitDialog(SongSettingsDialog.class);
        dialog.list(BaseDialog.TAB_LIST)
            .requireSelection(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION.get());
        dialogs.pressCancel(dialog);
    }

    @Test
    void testTakeFillsTheTitleFromTheLyricsAndChangesThePreview() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();

        dialog.button(SongSettingsDialog.TAKE_BUTTON).requireEnabled();
        var initialTitle = dialog.textBox(SongSettingsDialog.TITLE_FIELD).text();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        dialog.button(SongSettingsDialog.TAKE_BUTTON).click();
        app.pause();
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("Take fills the title from the lyrics")
            .isNotEqualTo(initialTitle)
            .isEqualTo(TAKEN_TITLE);
        requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Take");

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTakeIsDisabledOnANewSong() {
        score.newSong();
        var dialog = dialogs.openSongSettings();

        dialog.button(SongSettingsDialog.TAKE_BUTTON).requireDisabled();

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheNumberChangesTheTitlePreviewAsItIsTyped() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.NUMBER_FIELD), TYPED_NUMBER);
        requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "while the number is typed");

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheTitlePreviewShowsTheNormalizedTitleAsItIsTypedAndLeavingTheFieldNormalizesIt() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        var normalizedTitle = new SongTitle(TYPED_TITLE).text();
        assertThat(normalizedTitle).as("the typed title carries a typographic substitution").isNotEqualTo(TYPED_TITLE.strip());
        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "while the title is typed");

        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("leaving the title field normalizes it and strips its padding")
            .isEqualTo(normalizedTitle);
        assertThat(PixelCapture.samePixels(preview, capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW)))
            .as("the preview showed the normalized title while the raw one was typed")
            .isTrue();

        dialogs.pressCancel(dialog);
    }

    @Test
    void testChooseShowsTheChosenTitleFontAndResetShowsTheDefault() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var label = dialog.label(SongSettingsDialog.TITLE_FONT_LABEL);
        var fixtureDescription = label.text();
        var preview = capturePreview(dialog, SongSettingsDialog.TITLE_PREVIEW);

        chooseSmallestTitleFont(dialog);

        assertThat(label.text()).as("Choose shows the chosen title font").isNotEqualTo(fixtureDescription);
        preview = requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Choose");

        var defaultDescription = FontDescription.full(FontKey.TITLE.builtInFont());
        assertThat(label.text()).as("the chosen title font is not the default").isNotEqualTo(defaultDescription);

        dialog.button(SongSettingsDialog.TITLE_FONT_RESET_BUTTON).click();
        app.pause();

        assertThat(label.text()).as("Reset shows the default title font").isEqualTo(defaultDescription);
        requirePreviewChanged(dialog, SongSettingsDialog.TITLE_PREVIEW, preview, "after Reset");

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheFrameOfAFontNameTakesTheColorOfANewTheme() {
        var appearance = new AppearanceDriver(app);

        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            score.newSong();
            var dialog = dialogs.openSongSettings();
            var label = dialog.label(SongSettingsDialog.TITLE_FONT_LABEL).target();
            var lightColor = frameColor();
            assertLeftEdgeHasColor(label, lightColor, "in the light theme");

            appearance.switchTo(Appearance.DARK);

            var darkColor = frameColor();
            assertThat(darkColor).as("the themes have different frame colors").isNotEqualTo(lightColor);
            assertLeftEdgeHasColor(label, darkColor, "after the change to the dark theme");

            dialogs.pressCancel(dialog);
        });
    }

    private static Color frameColor() {
        return AppDriver.readOnEventThread(FlatLafKey.DIALOG_SONG_SETTINGS_FONT_LABEL_BORDER_COLOR::get);
    }

    private static void assertLeftEdgeHasColor(Component component, Color color, String when) {
        var image = PixelCapture.capture(component);

        assertThat(PixelCapture.containsColor(image, new Rectangle(0, 0, 1, image.getHeight()), color))
            .as("the frame has the color of the theme " + when)
            .isTrue();
    }

    @Test
    void testTheFontSearchSelectsTheFirstFamilyThatContainsTheTypedText() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var fontDialog = openTitleFontDialog(dialog);
        var searchField = fontDialog.textBox(FontDialog.SEARCH_FIELD);
        var familyList = fontDialog.list(FontDialog.FAMILY_LIST);
        var families = List.of(familyList.contents());

        var letter = letterMissingFromTheFirstOf(families);
        var firstMatch = firstFamilyContaining(families, letter);
        dialogs.enterText(searchField, letter);
        assertThat(familyList.selection())
            .as("one typed letter selects the first family that contains it")
            .containsExactly(firstMatch);

        var uniqueFamily = familyWithAUniqueNameOtherThan(firstMatch, families);
        dialogs.enterText(searchField, uniqueFamily);
        assertThat(familyList.selection())
            .as("a whole family name selects that family")
            .containsExactly(uniqueFamily);

        dialogs.pressCancel(fontDialog);
        dialogs.pressCancel(dialog);
    }

    @Test
    void testChoosingASizeInTheFontDialogResizesThePreview() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var fontDialog = openTitleFontDialog(dialog);
        var preview = app.robot().finder().findByType(fontDialog.target(), JTextArea.class, true);
        var sizeList = fontDialog.list(FontDialog.SIZE_LIST);
        var smallestSize = Integer.parseInt(sizeList.contents()[SMALLEST_SIZE_INDEX]);
        var psName = statedTitleFont().psName();
        assertThat(previewFontSize(preview))
            .as("the title font is not already the smallest size")
            .isNotCloseTo(outputSize(psName, smallestSize), within(FONT_SIZE_TOLERANCE));

        sizeList.selectItem(SMALLEST_SIZE_INDEX);
        app.pause();

        assertThat(previewFontSize(preview))
            .as("the preview takes the chosen size")
            .isCloseTo(outputSize(psName, smallestSize), within(FONT_SIZE_TOLERANCE));

        var spinner = app.robot().finder()
            .findByName(fontDialog.target(), FontDialog.SIZE_SPINNER, JSpinner.class, true);
        var field = AppDriver.readOnEventThread(() -> ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField());

        for (var size : SIZES_NOT_OFFERED) {
            assertThat(sizeList.contents()).as("the list does not offer the size").doesNotContain(String.valueOf(size));
            app.robot().click(field);
            app.pause();
            dialogs.replaceText(field, String.valueOf(size));
            GuiActionRunner.execute(() -> dialogs.dispatchKey(field, KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
            app.robot().waitForIdle();
            app.pause();

            assertThat(previewFontSize(preview))
                .as("the preview takes the typed size %d", size)
                .isCloseTo(outputSize(psName, size), within(FONT_SIZE_TOLERANCE));
        }

        dialogs.pressCancel(fontDialog);
        dialogs.pressCancel(dialog);
    }

    @Test
    void testTabAndShiftTabMoveTheFocusOutOfATextAreaAndBack() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var titleField = dialog.textBox(SongSettingsDialog.TITLE_FIELD).target();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), "One");

        GuiActionRunner.execute(() -> dialogs.dispatchKey(titleField, KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
        app.robot().waitForIdle();
        app.pause();

        assertThat(app.focusOwner()).as("Tab leaves the title field").isNotNull().isNotSameAs(titleField);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("Tab types nothing")
            .isEqualTo("One");

        var shiftTab = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
        GuiActionRunner.execute(() -> app.sendKey(assertNonNull(app.focusOwner()), shiftTab));

        awaitFocusOn(SongSettingsDialog.TITLE_FIELD);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheSubtitlePreviewExpandsAndCollapsesAndTheWindowKeepsItsHeight() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();

        assertThat(previewHeight(dialog)).as("the fixture has no subtitle, so its preview is collapsed").isZero();
        var heightAtOpening = windowHeight(dialog);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), TYPED_SUBTITLE);
        assertThat(previewHeight(dialog)).as("typing a subtitle expands its preview").isPositive();
        assertThat(windowHeight(dialog)).as("the tab has room for the subtitle, so the window keeps its height")
            .isEqualTo(heightAtOpening);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), EMPTY);
        assertThat(previewHeight(dialog)).as("emptying the subtitle collapses its preview").isZero();
        assertThat(windowHeight(dialog)).as("collapsing it leaves the window's height alone")
            .isEqualTo(heightAtOpening);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), TYPED_SUBTITLE);
        assertThat(windowHeight(dialog)).as("expanding it again leaves the window's height alone")
            .isEqualTo(heightAtOpening);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testEnterStartsTheSecondTitleLineWhichKeepsATypedSpaceAndAThirdLineIsRefused() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var titleField = dialog.textBox(SongSettingsDialog.TITLE_FIELD).target();
        var enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), "One");
        GuiActionRunner.execute(() -> dialogs.dispatchKey(titleField, enter));
        dialogs.typeKey(titleField, ' ');
        dialogs.typeKey(titleField, 'T');
        GuiActionRunner.execute(() -> dialogs.dispatchKey(titleField, enter));

        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("the title field holds two lines and every character typed")
            .isEqualTo("One\n T");

        dialogs.pressCancel(dialog);
    }

    @Test
    void testLeavingTheSubtitleFieldNormalizesIt() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), TYPED_SUBTITLE);
        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);

        assertThat(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD).text())
            .as("leaving the subtitle field normalizes it")
            .isEqualTo(new SongSubtitle(TYPED_SUBTITLE).text());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheMonthAndTheDayFollowTheYearAndTheMonthAndTheAttributionPreviewChangesAtEachStep() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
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
        app.pause();
        day.requireEnabled();
        preview = requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the month");

        day.selectItem(DAY);
        app.pause();
        requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the day");

        commitYear(dialog, EMPTY);
        month.requireDisabled().requireSelection(NO_CHOICE_INDEX);
        day.requireDisabled().requireSelection(NO_CHOICE_INDEX);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTabGoesFromATypedYearToTheMonth() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        var year = dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD);
        year.requireEmpty();

        dialogs.enterText(year, TYPED_YEAR);
        GuiActionRunner.execute(() -> dialogs.dispatchKey(year.target(), KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));

        awaitFocusOn(SongSettingsDialog.MUSIC_MONTH_COMBO);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheDaysFollowTheMonth() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        commitYear(dialog, TYPED_YEAR);

        requireDaysFollowTheMonth(dialog);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabs() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.NUMBER_FIELD), TYPED_NUMBER);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), TYPED_SUBTITLE);

        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        commitYear(dialog, TYPED_YEAR);
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).selectItem(MONTH);
        dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO).selectItem(DAY);
        app.pause();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.PLACE_FIELD), TYPED_PLACE);
        clickOn(dialog, SongSettingsDialog.MUSIC_YEAR_FIELD);

        dialogs.pressOk(dialog);

        var metadata = metadata();
        assertThat(metadata.title().text()).as("OK commits the title").isEqualTo(new SongTitle(TYPED_TITLE).text());
        assertThat(metadata.number().text()).as("OK commits the number").isEqualTo(TYPED_NUMBER);
        assertThat(metadata.subtitle().text()).as("OK commits the subtitle").isEqualTo(new SongSubtitle(TYPED_SUBTITLE).text());
        assertThat(metadata.attribution().place()).as("OK commits the place").isEqualTo(Attribution.PLACE_RULE.cleanEachLine(TYPED_PLACE));
        assertThat(metadata.attribution().music().credit().date()).as("OK commits the date").isEqualTo(new PartialDate.YearMonthDay(
            LocalDate.of(Integer.parseInt(TYPED_YEAR), MONTH, DAY)));
    }

    @Test
    void testTheScoreShowsANewTitleAfterOk() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var scoreTitle = PixelCapture.capture(titleComponent());
        var dialog = dialogs.openSongSettings();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);
        dialogs.pressOk(dialog);

        assertThat(PixelCapture.samePixels(scoreTitle, PixelCapture.capture(titleComponent())))
            .as("the score shows the committed title")
            .isFalse();
    }

    @Test
    void testTheSourceOfTheMusicChangesThePreviewAndOkCommitsIt() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.COMPOSER_FIELD), ANOTHER_PERSON);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
        var preview = capturePreview(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW);

        dialog.comboBox(SongSettingsDialog.MUSIC_SOURCE_COMBO).selectItem(MusicSource.OTHER.toString());
        app.pause();
        requirePreviewChanged(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW, preview, "after the source of the music");

        dialogs.pressOk(dialog);

        var attribution = metadata().attribution();
        assertThat(attribution.music().credit().source()).as("OK commits the source of the music").isEqualTo(MusicSource.OTHER);
        assertThat(attribution.words().source())
            .as("the source of the words stays").isEqualTo(LyricsSource.LYRICIST);

        dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialog.comboBox(SongSettingsDialog.MUSIC_SOURCE_COMBO).requireSelection(MusicSource.OTHER.toString());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        var title = dialog.textBox(SongSettingsDialog.TITLE_FIELD).text();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), NO_BREAK_SPACE);
        dialogs.button(dialog, Strings.DIALOG_BUTTON_OK.get()).requireDisabled();

        clickOn(dialog, SongSettingsDialog.NUMBER_FIELD);
        dialogs.dismissAlert(dialogs.awaitAlert().requireTitle(Strings.ALERT_TITLE_INVALID_ENTRY.get()));
        app.pause();

        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("leaving a blank title restores the title")
            .isEqualTo(title);
        dialogs.button(dialog, Strings.DIALOG_BUTTON_OK.get()).requireEnabled();

        dialogs.pressCancel(dialog);
    }

    @Test
    void testOneClickOnOkClosesTheDialogWhenLeavingTheTitleNormalizesIt() {
        score.newSong();
        var dialog = dialogs.openSongSettings();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("the title is not normalized before the click")
            .isEqualTo(TYPED_TITLE);
        dialogs.pressOk(dialog);

        dialog.requireNotVisible();
    }

    @Test
    void testOkShowsTheAlertOfARefusedNumberThatLostTheFocusOnAnotherTab() {
        score.newSong();
        var before = metadata();
        var dialog = dialogs.openSongSettings();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.NUMBER_FIELD), NUMBER_OUT_OF_RANGE);

        pressCancelAndReleaseBesideIt(dialog);
        assertThat(dialogs.showingAlerts()).as("the press on Cancel takes the focus with no alert").isEmpty();
        assertThat(focusOwnerName()).as("the number field lost the focus").isNotEqualTo(SongSettingsDialog.NUMBER_FIELD);
        assertThat(dialogs.isShowing(dialog)).as("a release beside Cancel leaves the dialog open").isTrue();

        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialogs.button(dialog, Strings.DIALOG_BUTTON_OK.get()).click();
        dialogs.dismissAlert(dialogs.awaitAlert().requireTitle(Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE.get()));
        app.pause();

        assertThat(dialogs.isShowing(dialog)).as("the alert leaves the dialog open").isTrue();
        dialog.list(BaseDialog.TAB_LIST).requireSelection(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE.get());
        awaitFocusOn(SongSettingsDialog.NUMBER_FIELD);
        assertThat(metadata()).as("the refused OK changes nothing").isEqualTo(before);

        dialogs.pressCancel(dialog);
    }

    private void pressCancelAndReleaseBesideIt(DialogFixture dialog) {
        var cancel = dialogs.cancelButton(dialog).target();
        var bounds = AppDriver.readOnEventThread(() -> new Rectangle(cancel.getLocationOnScreen(), cancel.getSize()));
        var center = new Point((int) bounds.getCenterX(), (int) bounds.getCenterY());

        app.drag(center, new Point(center.x - bounds.width, center.y));
    }

    @Test
    void testOneClickOnCancelClosesTheDialogWhenLeavingTheYearResizesIt() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);

        var heightWithoutYear = windowHeight(dialog);
        var previewHeightWithoutYear = preferredPreviewSize(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW).height;
        commitYear(dialog, TYPED_YEAR);
        assertThat(windowHeight(dialog))
            .as("the year moves the buttons past the pressed point")
            .isGreaterThan(heightWithoutYear + PRESS_DEPTH_PX);
        commitYear(dialog, EMPTY);
        assertThat(windowHeight(dialog)).as("emptying the year restores the height").isEqualTo(heightWithoutYear);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD), TYPED_YEAR);
        var cancel = dialogs.button(dialog, Strings.BUTTON_CANCEL.get()).target();
        var cancelWidth = AppDriver.readOnEventThread(cancel::getWidth);

        // The top edge: a button that moves down during the press leaves this point.
        app.robot().pressMouse(cancel, new Point(cancelWidth / 2, PRESS_DEPTH_PX));

        try {
            app.pause();
            assertThat(preferredPreviewSize(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW).height)
                .as("the press commits the year, and the preview gains a line")
                .isGreaterThan(previewHeightWithoutYear);
            assertThat(windowHeight(dialog))
                .as("the dialog keeps its height while the button is down")
                .isEqualTo(heightWithoutYear);
        } finally {
            app.robot().releaseMouseButtons();
        }

        app.pause();
        dialog.requireNotVisible();
    }

    @Test
    void testCancelDiscardsTheEditsOnBothTabsAndAReopeningShowsTheSongsValues() {
        score.newSong();
        var before = metadata();
        var dialog = dialogs.openSongSettings();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TYPED_TITLE);
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.PLACE_FIELD), TYPED_PLACE);

        dialogs.pressCancel(dialog);
        assertThat(metadata()).as("Cancel discards the edits on both tabs").isEqualTo(before);

        dialog = dialogs.openSongSettings();
        assertThat(dialog.textBox(SongSettingsDialog.TITLE_FIELD).text())
            .as("the reopened dialog shows the song's title")
            .isEqualTo(before.title().text());
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        assertThat(dialog.textBox(SongSettingsDialog.PLACE_FIELD).text())
            .as("the reopened dialog shows the song's place")
            .isEqualTo(before.attribution().place());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheDialogReopensWhereItWasClosed() {
        score.newSong();
        var dialog = dialogs.openSongSettings();

        var location = windowLocation(dialog);
        dialog.moveTo(new Point(location.x + MOVE_OFFSET_VIEW_PX, location.y + MOVE_OFFSET_VIEW_PX));
        app.robot().waitForIdle();
        var leftAt = windowLocation(dialog);
        dialogs.pressCancel(dialog);

        dialog = dialogs.openSongSettings();
        assertThat(windowLocation(dialog)).as("the dialog reopens where it was closed").isEqualTo(leftAt);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testAFontDialogThatWasMadeLargerReopensAtThatSize() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        var fontDialog = openTitleFontDialog(dialog);

        var openedAt = windowSize(fontDialog);
        fontDialog.resizeTo(
            new Dimension(openedAt.width + RESIZE_OFFSET_VIEW_PX, openedAt.height + RESIZE_OFFSET_VIEW_PX));
        app.robot().waitForIdle();
        var leftAt = windowSize(fontDialog);
        assertThat(leftAt).as("the font dialog was made larger").isNotEqualTo(openedAt);
        dialogs.pressCancel(fontDialog);

        fontDialog = openTitleFontDialog(dialog);
        assertThat(windowSize(fontDialog)).as("the font dialog reopens at the size it was closed with")
            .isEqualTo(leftAt);

        dialogs.pressCancel(fontDialog);
        dialogs.pressCancel(dialog);
    }

    @Test
    void testAnOpenDialogDisablesTheCommandThatOpensAnotherUntilItCloses() {
        score.newSong();
        var dialog = dialogs.openSongSettings();

        assertThat(app.isEnabled(AppDriver.actions().preferencesAction)).as("Settings while a dialog is open").isFalse();

        dialogs.pressCancel(dialog);
        app.pause();

        assertThat(app.isEnabled(AppDriver.actions().preferencesAction)).as("Settings after the dialog closed").isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(TitleKind.class)
    void testDoubleClickingATitleOpensTheTitleTabWithTheCaretInThatTitlesField(TitleKind kind) {
        var fieldName = switch (kind) {
            case TITLE -> SongSettingsDialog.TITLE_FIELD;
            case SUBTITLE -> SongSettingsDialog.SUBTITLE_FIELD;
        };
        score.loadFixture(SongFixture.TITLE_AND_SUBTITLE);
        score.enterSelectMode();

        app.doubleClickAt(score.titleScreenPoint(kind));
        var dialog = dialogs.awaitDialog(SongSettingsDialog.class);

        dialog.list(BaseDialog.TAB_LIST).requireSelection(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE.get());
        awaitFocusOn(fieldName);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testATitleFontReachesTheScoreOnOkAndLeavesItOnOneUndoAndComesBackOnRedo() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var cleanTitle = undo.cleanTitle();
        undo.assertUnmodified(cleanTitle, "the loaded fixture");
        requireTitleFontOtherThanTheDefault();
        var fixtureTitle = PixelCapture.capture(titleComponent());

        var dialog = dialogs.openSongSettings();
        chooseSmallestTitleFont(dialog);
        dialogs.pressOk(dialog);

        var smallestTitle = PixelCapture.capture(titleComponent());
        assertThat(smallestTitle.getHeight())
            .as("the height of the title in the score after OK with the smallest font")
            .isLessThan(fixtureTitle.getHeight());

        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_SONG_SETTINGS, cleanTitle);
        assertThat(PixelCapture.samePixels(fixtureTitle, PixelCapture.capture(titleComponent())))
            .as("after the same Undo, the score draws the title as it did before the edit")
            .isTrue();

        undo.redo();
        assertThat(PixelCapture.samePixels(smallestTitle, PixelCapture.capture(titleComponent())))
            .as("after Redo, the score draws the title as it did after OK")
            .isTrue();
    }

    private void requireTitleFontOtherThanTheDefault() {
        assertThat(fonts().getFont(FontKey.TITLE)).as("the fixture has a title font of its own")
            .isNotEqualTo(DocumentFonts.defaultFonts().getFont(FontKey.TITLE));
    }

    @Test
    void testABlockTextFontReachesTheTextBelowTheStavesOnOkAndLeavesItOnOneUndo() {
        score.loadFixture(SongFixture.TEXT_BLOCKS);
        var cleanTitle = undo.cleanTitle();
        var fixtureBlocks = PixelCapture.capture(ScoreDriver.lyricBlocks());

        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_BLOCK_TEXT);
        chooseSmallestSize(openFontDialog(dialog, SongSettingsDialog.BLOCK_TEXT_FONT_CHOOSE_BUTTON));
        dialogs.pressOk(dialog);

        assertThat(PixelCapture.capture(ScoreDriver.lyricBlocks()).getHeight())
            .as("the height of the text below the staves after OK with the smallest block text font")
            .isLessThan(fixtureBlocks.getHeight());

        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_SONG_SETTINGS, cleanTitle);
        assertThat(PixelCapture.samePixels(fixtureBlocks, PixelCapture.capture(ScoreDriver.lyricBlocks())))
            .as("after the same Undo, the score draws the text below the staves as before the edit")
            .isTrue();
    }

    /** A font setting row: the tab that shows it, its description label, its Reset button and its role. */
    private record FontRow(Strings.PlainKey tab, String label, String resetButton, FontKey fontKey) {}

    @Test
    void testResetOnEachFontRowShowsAndCommitsTheBuiltInFontOfItsRole() {
        score.loadFixture(SongFixture.EVERY_HEADER_PART);
        var expected = fonts();
        var rows = List.of(
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE, SongSettingsDialog.TITLE_FONT_LABEL,
                SongSettingsDialog.TITLE_FONT_RESET_BUTTON, FontKey.TITLE),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE, SongSettingsDialog.SUBTITLE_FONT_LABEL,
                SongSettingsDialog.SUBTITLE_FONT_RESET_BUTTON, FontKey.SUBTITLE),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION, SongSettingsDialog.ATTRIBUTION_FONT_LABEL,
                SongSettingsDialog.ATTRIBUTION_FONT_RESET_BUTTON, FontKey.ATTRIBUTION),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION,
                SongSettingsDialog.SUB_ATTRIBUTION_FONT_LABEL,
                SongSettingsDialog.SUB_ATTRIBUTION_FONT_RESET_BUTTON, FontKey.SUB_ATTRIBUTION),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_LYRICS, SongSettingsDialog.LYRICS_FONT_LABEL,
                SongSettingsDialog.LYRICS_FONT_RESET_BUTTON, FontKey.LYRICS),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_BLOCK_TEXT, SongSettingsDialog.BLOCK_TEXT_FONT_LABEL,
                SongSettingsDialog.BLOCK_TEXT_FONT_RESET_BUTTON, FontKey.BLOCK_TEXT),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_ANNOTATION, SongSettingsDialog.ANNOTATION_FONT_LABEL,
                SongSettingsDialog.ANNOTATION_FONT_RESET_BUTTON, FontKey.ANNOTATION),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES, SongSettingsDialog.FOOTNOTES_FONT_LABEL,
                SongSettingsDialog.FOOTNOTES_FONT_RESET_BUTTON, FontKey.FOOTNOTE),
            new FontRow(Strings.DIALOG_SONG_SETTINGS_TAB_PAGE_NUMBER, SongSettingsDialog.PAGE_NUMBER_FONT_LABEL,
                SongSettingsDialog.PAGE_NUMBER_FONT_RESET_BUTTON, FontKey.PAGE_NUMBER));
        assertThat(rows).extracting(FontRow::fontKey)
            .as("every role that the dialog shows has a row")
            .containsExactlyInAnyOrderElementsOf(EnumSet.complementOf(EnumSet.of(FontKey.BANGLA)));
        var dialog = dialogs.openSongSettings();

        for (var row : rows) {
            dialogs.selectTab(dialog, row.tab());
            var description = dialog.label(row.label());
            var before = description.text();

            dialog.button(row.resetButton()).click();

            assertThat(description.text()).as("the description of the font of " + row.fontKey())
                .isNotEqualTo(before);
            expected = expected.withFonts(List.of(row.fontKey().builtInFont()));
        }

        dialogs.pressOk(dialog);
        app.pause();

        assertThat(fonts()).as("OK commits the font of each row to its own role").isEqualTo(expected);
    }

    @Test
    void testTheResetTabGivesEveryRoleItsBuiltInFontAndItsMessageGoesWithTheTab() {
        score.loadFixture(SongFixture.EVERY_HEADER_PART);
        var cleanTitle = undo.cleanTitle();
        var fixtureFonts = fonts();
        assertThat(FontKey.values()).as("the fixture states a font other than the built-in one for every role")
            .noneMatch(key -> fixtureFonts.get(key).equals(key.builtInFont()));

        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_RESET);
        var result = dialog.label(SongSettingsDialog.RESET_ALL_RESULT_LABEL);
        assertThat(result.text()).as("no message shows before the reset").isBlank();

        var resetButton = dialog.button(SongSettingsDialog.RESET_ALL_BUTTON);
        resetButton.click();
        app.pause();
        assertThat(result.text()).as("the message of the reset")
            .isEqualTo(Strings.DIALOG_SONG_SETTINGS_RESET_DONE.get());

        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_TITLE);
        assertThat(dialog.label(SongSettingsDialog.TITLE_FONT_LABEL).text())
            .as("the font row of another tab shows the built-in font")
            .isEqualTo(FontDescription.full(FontKey.TITLE.builtInFont()));

        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_RESET);
        assertThat(result.text()).as("the message after another tab was selected").isBlank();

        // The first reset changes the fonts of the previews, and the height of the window follows them.
        // This one changes no font, so only the message can move the button.
        var placeBefore = AppDriver.readOnEventThread(resetButton.target()::getLocationOnScreen);
        resetButton.click();
        app.pause();
        assertThat(result.text()).as("the message of a second reset")
            .isEqualTo(Strings.DIALOG_SONG_SETTINGS_RESET_DONE.get());
        assertThat(AppDriver.readOnEventThread(resetButton.target()::getLocationOnScreen))
            .as("the button stays in its place when the message shows")
            .isEqualTo(placeBefore);

        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_TITLE);
        dialogs.pressOk(dialog);
        assertThat(fonts()).as("OK commits the built-in font of every role").isEqualTo(DocumentFonts.defaultFonts());

        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_SONG_SETTINGS, cleanTitle);
        assertThat(fonts()).as("the same Undo restores every font").isEqualTo(fixtureFonts);
    }

    @Test
    void testAcceptingTheFontDialogUnchangedKeepsTheStatedNameOfATitleFontThatIsNotInstalled() {
        score.loadFixture(SongFixture.TITLE_FONT_NOT_INSTALLED);
        var cleanTitle = undo.cleanTitle();
        var statedFont = statedTitleFont();
        assertThat(statedFont.resolve().getPSName())
            .as("the stated title font is not installed, so another font draws it")
            .isNotEqualTo(statedFont.psName());

        var dialog = dialogs.openSongSettings();
        dialogs.pressOk(openTitleFontDialog(dialog));
        dialogs.pressOk(dialog);

        assertThat(statedTitleFont()).as("the song keeps the title font that it states").isEqualTo(statedFont);
        undo.assertUnmodified(cleanTitle, "OK in both dialogs with no change");
    }
    @Test
    void testAnotherSizeAloneKeepsTheStatedNameOfATitleFontThatIsNotInstalled() {
        score.loadFixture(SongFixture.TITLE_FONT_NOT_INSTALLED);
        var statedFont = statedTitleFont();
        var smallest = FontKey.TITLE.sizes().least();
        assertThat(statedFont.size()).as("the smallest size is another one").isNotEqualTo(smallest);

        var dialog = dialogs.openSongSettings();
        chooseSmallestSize(openTitleFontDialog(dialog));
        dialogs.pressOk(dialog);
        app.pause();

        assertThat(statedTitleFont()).as("the song states the new size and the same name")
            .isEqualTo(statedFont.withSize(smallest));
    }

    @Test
    void testASmallerPageNumberFontLowersTheInkOfTheNumberOnlyAndOneUndoRestoresTheFooter() {
        score.loadFixture(SongFixture.TWO_PAGES);
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.SHOW_COPYRIGHT, true));
        app.pause();
        var row = ScoreDriver.footerRow(SECOND_PAGE);
        var numberStripWidth = row.width / FOOTER_STRIPS_FOR_THE_NUMBER;
        var numberArea = new Rectangle(row.x + row.width - numberStripWidth, row.y, numberStripWidth, row.height);
        var copyrightArea = new Rectangle(row.x, row.y, row.width / 2, row.height);
        var numberInk = ScoreDriver.footerInk(numberArea);
        var copyrightInk = ScoreDriver.footerInk(copyrightArea);
        assertThat(numberInk.isEmpty()).as("the second page shows its number").isFalse();
        assertThat(copyrightInk.isEmpty()).as("the second page shows the copyright line").isFalse();
        var pixels = footerPixels(row);

        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_PAGE_NUMBER);
        var fontDialog = openFontDialog(dialog, SongSettingsDialog.PAGE_NUMBER_FONT_CHOOSE_BUTTON);
        var sizes = FontKey.PAGE_NUMBER.sizes();
        assertThat(fontDialog.list(FontDialog.SIZE_LIST).contents()).as("the sizes of a page number")
            .startsWith(String.valueOf(sizes.least().points()))
            .endsWith(String.valueOf(sizes.greatest().points()));

        chooseSmallestSize(fontDialog);
        dialogs.pressOk(dialog);
        app.pause();

        assertThat(ScoreDriver.footerInk(numberArea).height).as("the ink of the number")
            .isPositive()
            .isLessThan(numberInk.height);
        assertThat(ScoreDriver.footerInk(copyrightArea)).as("the ink of the copyright line")
            .isEqualTo(copyrightInk);

        undo.undo();
        app.pause();

        assertThat(PixelCapture.samePixels(pixels, footerPixels(row))).as("one Undo restores the footer").isTrue();
    }

    @Test
    void testAnotherPageNumberSizeChangesTheFooterPreview() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_PAGE_NUMBER);
        var preview = capturePreview(dialog, SongSettingsDialog.FOOTER_PREVIEW);

        chooseSmallestSize(openFontDialog(dialog, SongSettingsDialog.PAGE_NUMBER_FONT_CHOOSE_BUTTON));
        app.pause();

        requirePreviewChanged(dialog, SongSettingsDialog.FOOTER_PREVIEW, preview, "after another page number size");

        dialogs.pressCancel(dialog);
    }

    @Test
    void testALargeFootnoteFontKeepsTheWidthOfTheDialogAndThePreviewNeedsNoScrollBar() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES);
        dialog.comboBox(SongSettingsDialog.FOOTNOTES_SOURCE_COMBO)
            .selectItem(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_MEDIUM.get());
        app.pause();
        var widthBefore = windowSize(dialog).width;
        var previewBefore = preferredPreviewSize(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW);

        chooseGreatestSize(
            openFontDialog(dialog, SongSettingsDialog.FOOTNOTES_FONT_CHOOSE_BUTTON), FontKey.FOOTNOTE);

        var preview = preferredPreviewSize(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW);
        var sampleOnOneLineWidth = AppDriver.readOnEventThread(() -> {
            var font = FontKey.FOOTNOTE.builtInFont().withSize(FontKey.FOOTNOTE.sizes().greatest()).resolve();
            var widthSs = TextMeasurement.textWidthSs(font, Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_MEDIUM.get());

            return ViewScale.NATURAL.toViewPx(widthSs).sizePx();
        });
        assertThat(preview.height).as("the preview takes the larger font").isGreaterThan(previewBefore.height);
        assertThat(preview.width).as("the preview wraps the sample").isLessThan(sampleOnOneLineWidth);

        assertThat(windowSize(dialog).width).as("the dialog keeps its width").isEqualTo(widthBefore);

        var scroll = previewScroll(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW);
        assertThat(scroll.scrollBarShows()).as("the preview has no vertical scroll bar").isFalse();
        assertThat(scroll.previewHeight()).as("the whole preview shows").isLessThanOrEqualTo(scroll.viewportHeight());

        dialogs.pressCancel(dialog);
    }

    /** An item of the source menu of the Footnotes tab, and the text that it shows. */
    private record FootnotesSource(String label, String text) {}

    private static final List<FootnotesSource> FOOTNOTES_SAMPLES = List.of(
        new FootnotesSource(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_SHORT.get(),
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_SHORT.get()),
        new FootnotesSource(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_MEDIUM.get(),
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_MEDIUM.get()),
        new FootnotesSource(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_LONG.get(),
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_LONG.get()));

    @Test
    void testTheFootnotesPreviewStartsWithTheFootnotesOfTheSongAndFollowsTheSource() {
        score.loadFixture(SongFixture.TEXT_BLOCKS);
        var footnotes = AppDriver.readOnEventThread(() -> score.song().getFootnotes());
        var sources = new ArrayList<FootnotesSource>();
        sources.add(new FootnotesSource(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_CURRENT.get(), footnotes));
        sources.addAll(FOOTNOTES_SAMPLES);

        var dialog = requireFootnotesSources(sources);

        for (var source : sources.reversed()) {
            selectFootnotesSource(dialog, source);
            requireFootnotesPreviewShows(dialog, source);
        }

        dialogs.pressCancel(dialog);
    }

    @Test
    void testASongWithNoFootnotesOffersOnlyTheSamplesAndStartsWithTheFirst() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);

        var dialog = requireFootnotesSources(FOOTNOTES_SAMPLES);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testAnotherFootnotesSourceLeavesNoScrollBarUnlessTheWindowHasTheFullUsableHeight() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES);

        var heightOfShort = previewHeightWithFootnotesSource(dialog, FOOTNOTES_SAMPLES.getFirst());
        var heightOfLong = previewHeightWithFootnotesSource(dialog, FOOTNOTES_SAMPLES.getLast());
        assertThat(heightOfLong).as("the long sample makes the preview higher").isGreaterThan(heightOfShort);

        dialogs.pressCancel(dialog);
    }

    /**
     * Selects {@code source}, and requires a window on the screen whose preview scrolls only when the
     * window can get no higher.
     *
     * @return the preferred height of the preview
     */
    private int previewHeightWithFootnotesSource(DialogFixture dialog, FootnotesSource source) {
        selectFootnotesSource(dialog, source);
        requireWindowAndOkOnTheScreen(dialog);

        if (previewScroll(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW).scrollBarShows()) {
            assertThat(windowHeight(dialog))
                .as("the window in which the preview of %s scrolls has the full usable height", source.label())
                .isEqualTo(usableArea(dialog).height);
        }

        return preferredPreviewSize(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW).height;
    }

    private void selectFootnotesSource(DialogFixture dialog, FootnotesSource source) {
        dialog.comboBox(SongSettingsDialog.FOOTNOTES_SOURCE_COMBO).selectItem(source.label());
        app.pause();
    }

    /**
     * Opens the dialog on the Footnotes tab, and requires the source menu to offer {@code sources}, with
     * the first one selected and shown in the preview.
     *
     * @return the dialog, which the caller must close
     */
    private DialogFixture requireFootnotesSources(List<FootnotesSource> sources) {
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES);
        var combo = dialog.comboBox(SongSettingsDialog.FOOTNOTES_SOURCE_COMBO);

        assertThat(combo.contents()).as("the sources")
            .containsExactlyElementsOf(sources.stream().map(FootnotesSource::label).toList());
        combo.requireSelection(sources.getFirst().label());
        requireFootnotesPreviewShows(dialog, sources.getFirst());

        return dialog;
    }

    private void requireFootnotesPreviewShows(DialogFixture dialog, FootnotesSource source) {
        var expected = AppDriver.readOnEventThread(() -> {
            var song = score.song();
            var text = TextBlockKind.footnotes(
                source.text(), song.getFonts().getFont(FontKey.FOOTNOTE), song.getLineWidthSs());
            var preview = MeasuredTextPreview.following(new Bindings(), () -> text);
            preview.setSize(preview.getPreferredSize());

            return preview;
        });

        assertThat(PixelCapture.samePixels(PixelCapture.capture(expected), capturePreview(dialog, SongSettingsDialog.FOOTNOTES_PREVIEW)))
            .as("the preview shows the text of %s as the score sets it", source.label())
            .isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(LargestFont.class)
    void testTheLargestFontLeavesTheWindowAndOkOnTheScreenAndThePreviewScrollsWhenItIsCut(LargestFont largest) {
        score.loadFixture(SongFixture.EVERY_HEADER_PART);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, largest.tab);

        var heightBefore = preferredPreviewSize(dialog, largest.preview).height;

        chooseGreatestSize(openFontDialog(dialog, largest.chooseButton), largest.role);

        assertThat(preferredPreviewSize(dialog, largest.preview).height).as("the preview takes the larger font")
            .isGreaterThan(heightBefore);
        requireWindowAndOkOnTheScreen(dialog);

        var scroll = previewScroll(dialog, largest.preview);
        assertThat(scroll.scrollBarShows())
            .as("the scroll bar shows exactly when the preview is higher than its viewport")
            .isEqualTo(scroll.previewHeight() > scroll.viewportHeight());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testAPreviewHigherThanTheScreenScrollsInAWindowOfTheFullUsableHeight() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);

        var heightOfOneLine = heightWithLyricistLines(dialog, 1);
        // Each height is rounded up to a whole pixel, so their difference can be almost one pixel more
        // than the exact height of a line, and over many lines that adds up to several lines.
        var leastLineHeight = heightWithLyricistLines(dialog, 2) - heightOfOneLine - 1;
        assertThat(leastLineHeight).as("one more line of the lyricist makes the preview higher").isPositive();
        var usableHeight = usableArea(dialog).height;
        var previewHeight = heightWithLyricistLines(dialog, usableHeight / leastLineHeight + 1);
        assertThat(previewHeight).as("the preview is higher than the screen").isGreaterThan(usableHeight);

        assertThat(previewScroll(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW).scrollBarShows())
            .as("the scroll bar shows")
            .isTrue();
        assertThat(windowHeight(dialog)).as("the window has the full usable height").isEqualTo(usableHeight);
        requireWindowAndOkOnTheScreen(dialog);

        dialogs.pressCancel(dialog);
    }

    /** Puts a lyricist of {@code lineCount} lines in the field and leaves it, which commits the name. */
    private int heightWithLyricistLines(DialogFixture dialog, int lineCount) {
        var field = dialog.textBox(SongSettingsDialog.LYRICIST_FIELD);
        var name = String.join("\n", Collections.nCopies(lineCount, ANOTHER_PERSON));

        // Not typed: the screen decides the number of lines, and the keys are not the promise.
        app.robot().click(field.target());
        GuiActionRunner.execute(() -> field.target().setText(name));
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
        app.robot().waitForIdle();
        app.pause();

        return preferredPreviewSize(dialog, SongSettingsDialog.ATTRIBUTION_PREVIEW).height;
    }

    /**
     * The attribution of this song has two lines, the fewest that a song can have, so no song gives the
     * window less height.
     */
    @Test
    void testATitleOfTheGreatestSizeThatWrapsNeedsNoScrollBarAndLeavesTheHeightOfTheWindow() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_RESET);
        dialog.button(SongSettingsDialog.RESET_ALL_BUTTON).click();
        app.pause();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_TITLE);
        chooseGreatestSize(openTitleFontDialog(dialog), FontKey.TITLE);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.SUBTITLE_FIELD), TYPED_SUBTITLE);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TITLE_OF_ONE_LINE);
        var heightOfOneLine = preferredPreviewSize(dialog, SongSettingsDialog.TITLE_PREVIEW).height;
        var windowHeightBefore = windowHeight(dialog);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.TITLE_FIELD), TITLE_OF_TWO_LINES);

        assertThat(preferredPreviewSize(dialog, SongSettingsDialog.TITLE_PREVIEW).height)
            .as("the title wraps onto a second line")
            .isGreaterThan(heightOfOneLine);
        assertThat(windowHeight(dialog)).as("the window keeps its height")
            .isEqualTo(windowHeightBefore)
            .isLessThan(usableArea(dialog).height);
        assertThat(previewScroll(dialog, SongSettingsDialog.TITLE_PREVIEW).scrollBarShows())
            .as("the scroll bar shows")
            .isFalse();

        dialogs.pressCancel(dialog);
    }

    private static Rectangle usableArea(DialogFixture dialog) {
        return AppDriver.readOnEventThread(() -> UsableArea.ofScreenOf((Window) dialog.target()).area());
    }

    private void requireWindowAndOkOnTheScreen(DialogFixture dialog) {
        var ok = dialogs.button(dialog, Strings.DIALOG_BUTTON_OK.get()).target();
        var usable = usableArea(dialog);
        var windowBounds = AppDriver.readOnEventThread(() -> new Rectangle(dialog.target().getBounds()));
        var okBounds = AppDriver.readOnEventThread(() -> new Rectangle(ok.getLocationOnScreen(), ok.getSize()));

        assertThat(usable.contains(windowBounds)).as("the window lies in the usable area of the screen").isTrue();
        assertThat(usable.contains(okBounds)).as("OK lies in the usable area of the screen").isTrue();
    }

    /** Chooses the greatest size of {@code role} in the font dialog and accepts it. */
    private void chooseGreatestSize(DialogFixture fontDialog, FontKey role) {
        var points = role.sizes().greatest().points();
        fontDialog.list(FontDialog.SIZE_LIST).selectItem(String.valueOf(points));
        dialogs.pressOk(fontDialog);
        app.pause();
    }

    private PreviewScroll previewScroll(DialogFixture dialog, String previewName) {
        var preview = namedComponent(dialog, previewName);

        return AppDriver.readOnEventThread(() -> {
            var pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, preview);
            var viewport = pane.getViewport();

            return new PreviewScroll(
                pane.getVerticalScrollBar().isVisible(),
                viewport.getView().getPreferredSize().height,
                viewport.getExtentSize().height);
        });
    }

    private static BufferedImage footerPixels(Rectangle row) {
        return PixelCapture.capture(ScoreDriver.scoreView()).getSubimage(row.x, row.y, row.width, row.height);
    }

    private static float previewFontSize(JTextArea preview) {
        return AppDriver.readOnEventThread(() -> preview.getFont().getSize2D());
    }

    /** The size of the font that draws a title font of {@code points} on the screen. */
    private static float outputSize(String psName, int points) {
        return AppDriver.readOnEventThread(() -> ViewScale.NATURAL
            .toOutputFont(new DocumentFont(FontKey.TITLE, psName, new FontSize(points)).resolve())
            .getSize2D());
    }

    private record PreviewScroll(boolean scrollBarShows, int previewHeight, int viewportHeight) {}

    /** A tab, its font's Choose button, its preview and the role of its font. */
    private enum LargestFont {
        TITLE(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE, SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON,
            SongSettingsDialog.TITLE_PREVIEW, FontKey.TITLE),
        ATTRIBUTION(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION,
            SongSettingsDialog.ATTRIBUTION_FONT_CHOOSE_BUTTON, SongSettingsDialog.ATTRIBUTION_PREVIEW,
            FontKey.ATTRIBUTION),
        BLOCK_TEXT(Strings.DIALOG_SONG_SETTINGS_TAB_BLOCK_TEXT, SongSettingsDialog.BLOCK_TEXT_FONT_CHOOSE_BUTTON,
            SongSettingsDialog.BLOCK_TEXT_PREVIEW, FontKey.BLOCK_TEXT);

        private final Strings.PlainKey tab;
        private final String chooseButton;
        private final String preview;
        private final FontKey role;

        LargestFont(Strings.PlainKey tab, String chooseButton, String preview, FontKey role) {
            this.tab = tab;
            this.chooseButton = chooseButton;
            this.preview = preview;
            this.role = role;
        }
    }


    private DocumentFont statedTitleFont() {
        return fonts().get(FontKey.TITLE);
    }

    @Test
    void testFileNewShowsTheDefaultTitleFont() {
        score.newSong();
        var newSongTitle = PixelCapture.capture(titleComponent());
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        requireTitleFontOtherThanTheDefault();

        app.clickMenuItem("File > New", item -> item.getAction() instanceof NewAction);

        assertThat(fonts().getFont(FontKey.TITLE)).as("a new song has the default title font")
            .isEqualTo(DocumentFonts.defaultFonts().getFont(FontKey.TITLE));
        assertThat(PixelCapture.samePixels(newSongTitle, PixelCapture.capture(titleComponent())))
            .as("the score draws the title as in a new song that follows no fixture")
            .isTrue();
    }

    @Test
    void testOkOnASongWithEveryPartOfItsHeaderOtherThanTheDefaultChangesNothing() {
        score.loadFixture(SongFixture.EVERY_HEADER_PART);
        var cleanTitle = undo.cleanTitle();
        var before = metadata();
        assertThat(before.number()).as("the fixture has a number").isInstanceOf(SongNumber.Numbered.class);
        assertThat(before.title().text()).as("the fixture has a title of its own").isEqualTo("Morning light");
        assertThat(before.subtitle().text()).as("the fixture has a subtitle").isEqualTo("A song of dawn");
        var attribution = before.attribution();
        assertThat(attribution).as("the fixture states every part of the attribution").isNotEqualTo(Attribution.DEFAULT);
        assertThat(attribution.words().date()).as("the words have a date of their own")
            .isInstanceOf(PartialDate.YearMonthDay.class);
        assertThat(attribution.words().source()).isEqualTo(LyricsSource.TEXT);
        assertThat(attribution.music().credit().source()).isEqualTo(MusicSource.OTHER);
        assertThat(attribution.music().arrangement()).isTrue();
        assertThat(attribution.unofficialTranslation()).isTrue();
        var fontsBefore = fonts();
        assertThat(FontKey.values()).allSatisfy(fontKey ->
            assertThat(fontsBefore.get(fontKey))
                .as("the fixture has a font of its own for " + fontKey)
                .isNotEqualTo(fontKey.builtInFont()));

        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialogs.pressOk(dialog);
        app.robot().waitForIdle();
        app.pause();

        assertThat(metadata()).as("OK keeps every value of the Attribution tab").isEqualTo(before);
        assertThat(fonts()).as("OK keeps every font").isEqualTo(fontsBefore);
        undo.assertUnmodified(cleanTitle, "an unchanged OK");
    }

    private enum OkGesture {
        CLICK,
        ENTER
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(OkGesture.class)
    void testOkOnAComposerWhoseYearsExcludeTheDateClearsItWithAWarningAndTheNextOkCommits(OkGesture gesture) {
        score.loadFixture(SongFixture.DATE_AFTER_2007);
        var dialog = openOnASongByAnotherPerson();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.COMPOSER_FIELD), CreditedName.SRI_CHINMOY.text());

        switch (gesture) {
            case CLICK -> {
                dialogs.button(dialog, Strings.DIALOG_BUTTON_OK.get()).click();
                dismissDateClearedWarning();
            }
            case ENTER -> {
                var composer = dialog.textBox(SongSettingsDialog.COMPOSER_FIELD).target();
                dialogs.awaitAlert(() -> dialogs.dispatchKey(composer, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)));
                dismissDateClearedWarning();
            }
        }

        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing))
            .as("the warning leaves the dialog open")
            .isTrue();
        requireNoMusicDate(dialog);

        dialogs.pressOk(dialog);

        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing))
            .as("the next OK closes the dialog")
            .isFalse();
        var credit = metadata().attribution().music().credit();
        assertThat(credit.name()).as("it commits the composer").isEqualTo(CreditedName.SRI_CHINMOY);
        assertThat(credit.date()).as("it commits no date").isEqualTo(PartialDate.EmptyDate.INSTANCE);
    }

    @Test
    void testLeavingAComposerWhoseYearsExcludeTheDateClearsThatDateWithAWarningAndMovesTheFocus() {
        score.loadFixture(SongFixture.DATE_AFTER_2007);
        var dialog = openOnASongByAnotherPerson();

        var composer = changeComposerToSriChinmoyAndTabAway(dialog);

        requireNoMusicDate(dialog);
        Pause.pause(new Condition("Tab moves the focus out of the composer field") {
            @Override
            public boolean test() {
                var owner = app.focusOwner();
                return owner != null && owner != composer;
            }
        }, Timeout.timeout(FOCUS_TIMEOUT_MS));

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheWordsTakeTheYearsOfTheLyricistNotOfTheComposer() {
        score.loadFixture(SongFixture.DATE_AFTER_2007);
        var dialog = openOnASongByAnotherPerson();
        changeComposerToSriChinmoyAndTabAway(dialog);

        clickOn(dialog, SongSettingsDialog.DIFFERENT_DATE_CHECK);
        commitYear(dialog, dialog.textBox(SongSettingsDialog.WORDS_YEAR_FIELD), YEAR_TEXT_OF_ANOTHER_PERSON);

        assertThat(dialogs.showingAlerts()).as("the words take the years of the lyricist, not of the composer").isEmpty();

        dialogs.pressCancel(dialog);
    }

    @Test
    void testABlankLyricistTakesTheComposerAndClearsAWordsDateThatTheComposersYearsExclude() {
        score.loadFixture(SongFixture.DATE_AFTER_2007);
        var dialog = openOnASongByAnotherPerson();
        changeComposerToSriChinmoyAndTabAway(dialog);
        clickOn(dialog, SongSettingsDialog.DIFFERENT_DATE_CHECK);
        commitYear(dialog, dialog.textBox(SongSettingsDialog.WORDS_YEAR_FIELD), YEAR_TEXT_OF_ANOTHER_PERSON);

        dialogs.enterText(dialog.textBox(SongSettingsDialog.LYRICIST_FIELD), EMPTY);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
        dismissDateClearedWarning();

        dialog.textBox(SongSettingsDialog.WORDS_YEAR_FIELD).requireEmpty();
        assertThat(dialog.textBox(SongSettingsDialog.LYRICIST_FIELD).text())
            .as("a blank lyricist takes the composer")
            .isEqualTo(CreditedName.SRI_CHINMOY.text());
        awaitFocusOn(SongSettingsDialog.PLACE_FIELD);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing() {
        score.loadFixture(SongFixture.DATE_AFTER_2007);
        var before = metadata();
        var dialog = openOnASongByAnotherPerson();
        dialogs.enterText(dialog.textBox(SongSettingsDialog.COMPOSER_FIELD), CreditedName.SRI_CHINMOY.text());

        dialogs.pressCancel(dialog);

        assertThat(dialogs.showingAlerts()).as("Cancel warns of nothing").isEmpty();
        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing)).as("Cancel closes the dialog").isFalse();
        assertThat(metadata()).as("Cancel changes nothing").isEqualTo(before);
    }

    @Test
    void testAComposerOtherThanSriChinmoyAcceptsAYearAfter2007WithNoAlert() {
        score.newSong();
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);
        dialogs.enterText(dialog.textBox(SongSettingsDialog.COMPOSER_FIELD), ANOTHER_PERSON);

        commitYear(dialog, YEAR_TEXT_OF_ANOTHER_PERSON);

        assertThat(dialogs.showingAlerts()).as("another person may have the year").isEmpty();

        dialogs.pressCancel(dialog);
    }

    @Test
    void testATypedYearOutsideTheYearsOfTheComposerWarnsAndKeepsTheFocus() {
        score.newSong();
        assertThat(metadata().attribution().music().credit().name()).as("a new song is by Sri Chinmoy")
            .isEqualTo(CreditedName.SRI_CHINMOY);
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);

        commitYear(dialog, YEAR_TEXT_OF_ANOTHER_PERSON);
        dialogs.dismissAlert(dialogs.awaitAlert().requireTitle(Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE.get()));
        app.pause();

        awaitFocusOn(SongSettingsDialog.MUSIC_YEAR_FIELD);
        dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD).requireText(YEAR_TEXT_OF_ANOTHER_PERSON);
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).requireDisabled();

        dialogs.pressCancel(dialog);
    }

    /**
     * Opens the dialog on its Attribution tab, on the {@link SongFixture#DATE_AFTER_2007} fixture,
     * whose music has another composer and a full date that Sri Chinmoy cannot have. Edits nothing.
     */
    private DialogFixture openOnASongByAnotherPerson() {
        var dialog = dialogs.openSongSettings();
        dialogs.selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION);

        assertThat(yearOfTheMusicDate()).as("the fixture's year is one that Sri Chinmoy cannot have")
            .isEqualTo(YEAR_OF_ANOTHER_PERSON);

        return dialog;
    }

    private int yearOfTheMusicDate() {
        var date = (PartialDate.YearMonthDay) metadata().attribution().music().credit().date();

        return date.date().getYear();
    }

    /**
     * Changes the composer to Sri Chinmoy and presses Tab, which clears the music date that his
     * years exclude, with a warning that this dismisses.
     *
     * @return the composer field
     */
    private JTextComponent changeComposerToSriChinmoyAndTabAway(DialogFixture dialog) {
        var composer = dialog.textBox(SongSettingsDialog.COMPOSER_FIELD).target();

        dialogs.enterText(dialog.textBox(SongSettingsDialog.COMPOSER_FIELD), CreditedName.SRI_CHINMOY.text());
        dialogs.awaitAlert(() -> dialogs.dispatchKey(composer, KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
        dismissDateClearedWarning();

        return composer;
    }

    private void dismissDateClearedWarning() {
        dialogs.dismissAlert(dialogs.awaitAlert().requireTitle(Strings.ALERT_TITLE_DATE_CLEARED.get()));
        app.pause();
        assertThat(dialogs.showingAlerts()).as("one warning shows").isEmpty();
    }

    private static void requireNoMusicDate(DialogFixture dialog) {
        dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD).requireEmpty();
        dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO).requireDisabled().requireSelection(NO_CHOICE_INDEX);
        dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO).requireDisabled().requireSelection(NO_CHOICE_INDEX);
    }

    private DialogFixture openTitleFontDialog(DialogFixture dialog) {
        return openFontDialog(dialog, SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON);
    }

    private DialogFixture openFontDialog(DialogFixture dialog, String chooseButtonName) {
        dialog.button(chooseButtonName).click();

        return dialogs.awaitDialog(FontDialog.class);
    }

    private void chooseSmallestTitleFont(DialogFixture dialog) {
        chooseSmallestSize(openTitleFontDialog(dialog));
    }

    private void chooseSmallestSize(DialogFixture fontDialog) {
        fontDialog.list(FontDialog.SIZE_LIST).selectItem(SMALLEST_SIZE_INDEX);
        dialogs.pressOk(fontDialog);
    }

    /** A letter that some family contains and the first does not. */
    private static String letterMissingFromTheFirstOf(List<String> families) {
        return IntStream.rangeClosed('a', 'z')
            .mapToObj(Character::toString)
            .filter(letter -> !containsIgnoringCase(families.getFirst(), letter))
            .filter(letter -> families.stream().anyMatch(family -> containsIgnoringCase(family, letter)))
            .findFirst()
            .orElseThrow();
    }

    private static String firstFamilyContaining(List<String> families, String text) {
        return families.stream().filter(family -> containsIgnoringCase(family, text)).findFirst().orElseThrow();
    }

    /** A family other than {@code excluded} whose name is in no other family's name. */
    private static String familyWithAUniqueNameOtherThan(String excluded, List<String> families) {
        return families.stream()
            .filter(family -> !family.equals(excluded))
            .filter(family -> families.stream().filter(other -> containsIgnoringCase(other, family)).count() == 1)
            .findFirst()
            .orElseThrow();
    }

    private static boolean containsIgnoringCase(String family, String text) {
        return family.toLowerCase(Locale.ENGLISH).contains(text.toLowerCase(Locale.ENGLISH));
    }

    private void requireDaysFollowTheMonth(DialogFixture dialog) {
        var month = dialog.comboBox(SongSettingsDialog.MUSIC_MONTH_COMBO);
        var day = dialog.comboBox(SongSettingsDialog.MUSIC_DAY_COMBO);
        var daysInFebruary = YearMonth.of(Integer.parseInt(TYPED_YEAR), Month.FEBRUARY).lengthOfMonth();

        month.selectItem(Month.JANUARY.getValue());
        day.selectItem(Month.JANUARY.maxLength());
        month.selectItem(Month.FEBRUARY.getValue());
        app.pause();

        day.requireSelection(NO_CHOICE_INDEX);
        assertThat(day.contents()).as("February offers its own days after \"no day\"").hasSize(daysInFebruary + 1);

        day.selectItem(daysInFebruary);
        month.selectItem(Month.JANUARY.getValue());
        app.pause();
        day.requireSelection(daysInFebruary);
    }

    /** The year field commits when it loses focus. */
    private void commitYear(DialogFixture dialog, String year) {
        commitYear(dialog, dialog.textBox(SongSettingsDialog.MUSIC_YEAR_FIELD), year);
    }

    private void commitYear(DialogFixture dialog, JTextComponentFixture yearField, String year) {
        dialogs.enterText(yearField, year);
        clickOn(dialog, SongSettingsDialog.PLACE_FIELD);
    }

    private void awaitFocusOn(String fieldName) {
        Pause.pause(new Condition("the caret moves to " + fieldName) {
            @Override
            public boolean test() {
                return fieldName.equals(focusOwnerName());
            }
        }, Timeout.timeout(FOCUS_TIMEOUT_MS));
    }

    private @Nullable String focusOwnerName() {
        var owner = app.focusOwner();

        return owner == null ? null : GuiActionRunner.execute(owner::getName);
    }

    private void clickOn(DialogFixture dialog, String name) {
        app.click(namedComponent(dialog, name));
    }

    private JComponent namedComponent(DialogFixture dialog, String name) {
        return app.robot().finder().findByName(dialog.target(), name, JComponent.class, true);
    }

    private BufferedImage capturePreview(DialogFixture dialog, String previewName) {
        return PixelCapture.capture(namedComponent(dialog, previewName));
    }

    /** Asserts that the preview differs from {@code before}, and answers it as it is now. */
    private BufferedImage requirePreviewChanged(
        DialogFixture dialog, String previewName, BufferedImage before, String when
    ) {
        var after = capturePreview(dialog, previewName);
        assertThat(PixelCapture.samePixels(before, after)).as(previewName + " changes " + when).isFalse();

        return after;
    }

    private static int windowHeight(DialogFixture dialog) {
        return windowSize(dialog).height;
    }

    private static Dimension windowSize(DialogFixture dialog) {
        return AppDriver.readOnEventThread(dialog.target()::getSize);
    }

    private static Point windowLocation(DialogFixture dialog) {
        return AppDriver.readOnEventThread(dialog.target()::getLocation);
    }

    private int previewHeight(DialogFixture dialog) {
        var preview = app.robot().finder()
            .findByName(dialog.target(), SongSettingsDialog.SUBTITLE_PREVIEW, JComponent.class, false);

        return AppDriver.readOnEventThread(preview::getHeight);
    }

    private Dimension preferredPreviewSize(DialogFixture dialog, String previewName) {
        var preview = namedComponent(dialog, previewName);

        return AppDriver.readOnEventThread(preview::getPreferredSize);
    }

    private SongMetadata metadata() {
        return AppDriver.readOnEventThread(() -> score.song().getMetadata());
    }

    private DocumentFonts fonts() {
        return AppDriver.readOnEventThread(() -> score.song().getFonts());
    }

    private Component titleComponent() {
        return ScoreDriver.titleComponent(TitleKind.TITLE);
    }
}
