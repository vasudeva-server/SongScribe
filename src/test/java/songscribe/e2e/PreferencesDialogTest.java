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
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.checks.TestNames;
import songscribe.layout.PageModel;
import songscribe.lookandfeel.Shade;
import songscribe.midi.MidiProgram;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.PrefsValue;
import songscribe.prefs.StartupAction;
import songscribe.ui.Appearance;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PreviewRecorder;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.samePixels;

/**
 * The Preferences window's controls along the paths a user takes: a radio click on the General
 * tab, a reopening, a slider drag and the Instruments tab, and what the open window stops and
 * dims.
 * <p>
 * Every key a test writes gets back the value it had before the method, because every later method
 * in the JVM reads the same preferences store.
 */
class PreferencesDialogTest extends E2ETest {

    private static final List<PrefsKey<?>> WRITTEN_KEYS = List.of(
        PrefsKey.PAGE_SIZE,
        PrefsKey.UNITS,
        PrefsKey.STARTUP_ACTION,
        PrefsKey.PLAY_INSERTED_NOTE,
        PrefsKey.PLAY_SELECTED_NOTE,
        PrefsKey.PLAYBACK_NOTE_DURATION,
        PrefsKey.PLAYBACK_VOLUME,
        PrefsKey.PLAYBACK_TEMPO,
        PrefsKey.INSTRUMENT,
        PrefsKey.DIALOG_GEOMETRY
    );

    private final DialogDriver dialogs = new DialogDriver(app);
    private final AppearanceDriver appearance = new AppearanceDriver(app);
    private final PlaybackDriver playback = new PlaybackDriver();
    private List<Runnable> restorers = List.of();

    static Stream<String> playSliders() {
        return Stream.of(
            PreferencesDialog.DURATION_SLIDER,
            PreferencesDialog.VOLUME_SLIDER,
            PreferencesDialog.TEMPO_SLIDER);
    }

    static Stream<String> playChecks() {
        return Stream.of(
            PreferencesDialog.PLAY_INSERTED_NOTE_CHECK,
            PreferencesDialog.PLAY_SELECTED_NOTE_CHECK);
    }

    static Stream<RadioGroup<?>> radioGroups() {
        return Stream.of(
            new RadioGroup<>("page size", pageSizeRadios(), PrefsKey.PAGE_SIZE, PageModel.Size.class),
            new RadioGroup<>("length unit", unitRadios(), PrefsKey.UNITS, LengthUnit.class),
            new RadioGroup<>("startup action", startupActionRadios(), PrefsKey.STARTUP_ACTION, StartupAction.class));
    }

    /** A test that clicks another instrument needs a second row. */
    private static final int MIN_INSTRUMENT_COUNT = 2;

    private static final String SETTINGS_ITEM_PREFIX = "Settings";

    @BeforeEach
    void rememberPreferences() {
        restorers = AppDriver.readOnEventThread(
            () -> Stream.concat(
                WRITTEN_KEYS.stream().map(PreferencesDialogTest::restorer),
                Stream.of(loopButtonRestorer())).toList());
    }

    private static Runnable loopButtonRestorer() {
        var loop = PlaybackController.LOOP_PLAYBACK_ACTION;
        var wasSelected = loop.isSelected();

        return () -> loop.setSelected(wasSelected);
    }

    private static <T> Runnable restorer(PrefsKey<T> key) {
        var value = Prefs.get(key);

        return () -> Prefs.put(key, value);
    }

    @AfterEach
    void stopSoundAndClosePreferences() {
        playback.stopPlayback();

        for (var dialog : showingPreferencesWindows()) {
            app.robot().close(dialog);
        }

        app.robot().waitForIdle();
        GuiActionRunner.execute(() -> restorers.forEach(Runnable::run));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radioGroups")
    void testEachGeneralRadioSelectsOnOneClickAndKeepsItsValueAfterReopening(RadioGroup<?> group) {
        requireRadiosKeepTheirValues(group);
    }

    @Test
    void testEachAppearanceRadioSelectsOnOneClickAndRetintsTheApplication() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.SYSTEM);
            var dialog = dialogs.openPreferences();
            var radios = appearanceRadios();
            assertThat(radios.keySet()).as("a radio for every Appearance").containsExactly(Appearance.values());

            clickAppearance(dialog, radios, Appearance.LIGHT);
            var light = capture(MainFrame.getInstance().getContentPane());
            assertThat(AppearanceDriver.themeShade()).as("the light radio gives a light theme").isEqualTo(Shade.LIGHT);

            clickAppearance(dialog, radios, Appearance.DARK);
            var dark = capture(MainFrame.getInstance().getContentPane());
            assertThat(AppearanceDriver.themeShade()).as("the dark radio gives a dark theme").isEqualTo(Shade.DARK);
            assertThat(samePixels(light, dark)).as("the window is retinted").isFalse();

            clickAppearance(dialog, radios, Appearance.SYSTEM);
        });
    }

    @Test
    void testAPageSizeChangeLaysOutTheOpenScoreAgain() {
        score.newSong();

        var dialog = dialogs.openPreferences();

        dialog.radioButton(PreferencesDialog.LETTER_RADIO).click();
        app.robot().waitForIdle();
        var letterMarginViewPx = scoreLeftMarginViewPx();

        dialog.radioButton(PreferencesDialog.A4_RADIO).click();
        app.robot().waitForIdle();

        assertThat(scoreLeftMarginViewPx())
            .as("the narrower A4 page centers the line with a smaller margin, with the window still open")
            .isLessThan(letterMarginViewPx);
    }

    @Test
    void testTheSettingsMenuItemIsDimmedWhileTheWindowIsOpen() {
        score.newSong();

        app.selectApplicationMenuItem(SETTINGS_ITEM_PREFIX);
        var dialog = dialogs.awaitDialog(PreferencesDialog.class);

        assertThat(app.isApplicationMenuItemEnabled(SETTINGS_ITEM_PREFIX)).as("dimmed under the window").isFalse();

        app.robot().close(dialog.target());
        app.robot().waitForIdle();

        assertThat(app.isApplicationMenuItemEnabled(SETTINGS_ITEM_PREFIX)).as("enabled after the window").isTrue();
    }

    @Test
    void testAnAppearanceSwitchedWhileTheWindowIsOpenMovesItsRadio() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.SYSTEM);
            var dialog = dialogs.openPreferences();
            var radios = appearanceRadios();

            appearance.switchTo(Appearance.DARK);

            assertOnlySelected(dialog, radios, Appearance.DARK);
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("playChecks")
    void testAPlayCheckShowsItsStoredValueAfterReopening(String name) {
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);

        var check = dialog.checkBox(name);
        var before = isSelected(() -> check.target().isSelected());
        check.click();
        var shown = isSelected(() -> check.target().isSelected());
        assertThat(shown).as(name + " after the click").isEqualTo(!before);

        app.robot().close(dialog.target());
        app.robot().waitForIdle();
        var reopened = dialogs.openPreferences();
        dialogs.selectTab(reopened, Strings.LABEL_PREFS_TAB_PLAY);

        assertThat(isSelected(reopened.checkBox(name).target()::isSelected)).as(name).isEqualTo(!before);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("playSliders")
    void testAPlaySliderShowsItsStoredValueAfterReopening(String name) {
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);

        var slider = dialog.slider(name);
        var target = slider.target();
        var stop = AppDriver.readOnEventThread(() -> target.getValue() == target.getMinimum() ? target.getMaximum() : target.getMinimum());
        slider.slideTo(stop);
        app.robot().waitForIdle();

        app.robot().close(dialog.target());
        app.robot().waitForIdle();
        var reopened = dialogs.openPreferences();
        dialogs.selectTab(reopened, Strings.LABEL_PREFS_TAB_PLAY);

        var shown = reopened.slider(name).target();
        assertThat(GuiActionRunner.execute(shown::getValue)).as(name).isEqualTo(stop);
    }

    @Test
    void testADragChangesTheSettingAtAStopBeforeTheRelease() {
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER).target();

        var stored = tempoPosition();
        var stops = AppDriver.readOnEventThread(() -> new SliderStops(slider));
        var target = stored == stops.first() ? stops.second() : stops.first();

        GuiActionRunner.execute(() -> {
            slider.setValueIsAdjusting(true);
            slider.setValue(target);
        });
        app.robot().waitForIdle();

        assertThat(tempoPosition()).as("the setting at a stop, before the release").isEqualTo(target);

        GuiActionRunner.execute(() -> slider.setValueIsAdjusting(false));
    }

    @Test
    void testTheInstrumentsTabShowsTheStoredInstrumentSelected() {
        var loaded = loadedInstruments().stream().map(Instrument::program).toList();
        var defaultProgram = Prefs.getDefault(PrefsKey.INSTRUMENT);
        var stored = loaded.stream()
            .filter(program -> !program.equals(defaultProgram))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the sound file has only the default instrument"));
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.INSTRUMENT, stored));

        var dialog = openInstrumentsTab();
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST).target();

        assertThat(AppDriver.readOnEventThread(list::getSelectedIndex))
            .as("the row of the stored instrument")
            .isEqualTo(loaded.indexOf(stored));
    }

    @Test
    void testAStoredInstrumentThatIsNotLoadedShowsTheDefaultAndStaysStored() {
        var instruments = loadedInstruments();
        var loaded = instruments.stream().map(Instrument::program).toList();
        var missing = IntStream.rangeClosed(0, MidiProgram.MAX_NUMBER)
            .mapToObj(MidiProgram::new)
            .filter(program -> !loaded.contains(program))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the sound file has every program"));
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.INSTRUMENT, missing));

        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST).target();

        assertThat(AppDriver.readOnEventThread(list::getSelectedIndex))
            .as("the row of the default instrument")
            .isEqualTo(loaded.indexOf(Prefs.getDefault(PrefsKey.INSTRUMENT)));

        app.robot().close(dialog.target());
        app.robot().waitForIdle();

        assertThat(storedInstrument()).as("the stored instrument").isEqualTo(missing.number());
    }

    @Test
    void testAClickOnAnInstrumentStoresItAndTheScalePlaysOnTheStoredOne() {
        var instruments = loadedInstruments();
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST);
        var storedRow = AppDriver.readOnEventThread(list.target()::getSelectedIndex);
        var clickedRow = storedRow == 0 ? 1 : 0;
        var clickedProgram = instruments.get(clickedRow).program().number();

        list.clickItem(clickedRow);
        app.robot().waitForIdle();
        assertThat(AppDriver.readOnEventThread(list.target()::getSelectedIndex))
            .as("the clicked row")
            .isEqualTo(clickedRow);
        assertThat(storedInstrument()).as("the click stores the instrument").isEqualTo(clickedProgram);

        dialog.button(PreferencesDialog.SCALE_BUTTON).click();
        app.robot().waitForIdle();
        assertThat(playback.isSequencerRunning()).as("the scale plays").isTrue();
        assertThat(playback.programNumber()).as("the instrument of the scale").isEqualTo(clickedProgram);

        list.clickItem(storedRow);
        app.robot().waitForIdle();
        assertThat(playback.isSequencerRunning()).as("the scale plays after another click").isTrue();
        assertThat(playback.programNumber())
            .as("the instrument of the scale after another click")
            .isEqualTo(instruments.get(storedRow).program().number());

        dialog.button(PreferencesDialog.SCALE_BUTTON).click();
        playback.awaitSequencerStop();
    }

    @Test
    void testAClickOnTheStoredInstrumentLetsTheScaleContinue() {
        var dialog = openInstrumentsTab();
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST);
        var storedRow = AppDriver.readOnEventThread(list.target()::getSelectedIndex);
        clickScaleButton(dialog);
        assertThat(playback.isSequencerRunning()).as("the scale plays").isTrue();
        var sequence = playback.sequence();

        list.clickItem(storedRow);
        app.robot().waitForIdle();

        assertThat(playback.isSequencerRunning()).as("the scale plays after the click").isTrue();
        assertThat(playback.sequence()).as("the scale that plays after the click").isSameAs(sequence);
    }

    @Test
    void testOnlyTheLeftButtonOnTheStoredInstrumentPreviewsIt() {
        var dialog = openInstrumentsTab();
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST);
        var storedRow = AppDriver.readOnEventThread(list.target()::getSelectedIndex);
        var recorder = AppDriver.readOnEventThread(PreviewRecorder::install);

        try {
            list.item(storedRow).rightClick();
            app.robot().waitForIdle();
            assertThat(AppDriver.readOnEventThread(recorder::sent)).as("after a right click").isEmpty();

            list.clickItem(storedRow);
            app.robot().waitForIdle();
            assertThat(AppDriver.readOnEventThread(recorder::sent))
                .as("after a left click")
                .extracting(PreviewRecorder.Sent::kind)
                .startsWith(PreviewRecorder.Kind.NOTE_ON);
        } finally {
            GuiActionRunner.execute(recorder::close);
        }
    }

    @Test
    void testOnlyTheLeftButtonOnAnAppearancePictureSelectsItsAppearance() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            var dialog = dialogs.openPreferences();
            var radio = dialog.radioButton(PreferencesDialog.DARK_APPEARANCE_RADIO).target();
            var picture = AppDriver.readOnEventThread(() -> Stream.of(radio.getParent().getComponents())
                .filter(JLabel.class::isInstance)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the radio has no picture")));

            app.robot().rightClick(picture);
            app.robot().waitForIdle();
            assertThat(AppearanceDriver.themeShade()).as("after a right click").isEqualTo(Shade.LIGHT);

            app.robot().click(picture);
            app.robot().waitForIdle();
            assertThat(AppearanceDriver.themeShade()).as("after a left click").isEqualTo(Shade.DARK);
        });
    }

    private static List<Instrument> loadedInstruments() {
        var state = GuiActionRunner.execute(() -> MidiController.instruments().get());
        assertThat(state).as("the synthesizer loaded its instruments").isInstanceOf(InstrumentState.Loaded.class);
        var instruments = ((InstrumentState.Loaded) Objects.requireNonNull(state)).instruments();
        assertThat(instruments).hasSizeGreaterThanOrEqualTo(MIN_INSTRUMENT_COUNT);

        return instruments;
    }

    @Test
    void testAClickOnTheScaleButtonNamesTheNextClickAndMovesNothing() {
        var dialog = openInstrumentsTab();
        assertScaleButtonNames(dialog, "before the first click", ScaleClick.PLAY);
        var windowSize = GuiActionRunner.execute(() -> dialog.target().getSize());
        var listBounds = instrumentListBoundsIn(dialog);

        clickScaleButton(dialog);

        assertScaleButtonNames(dialog, "while the scale plays", ScaleClick.STOP);
        assertThat(GuiActionRunner.execute(() -> dialog.target().getSize()))
            .as("the window size while the scale plays").isEqualTo(windowSize);
        assertThat(instrumentListBoundsIn(dialog))
            .as("the instrument list while the scale plays").isEqualTo(listBounds);

        clickScaleButton(dialog);

        assertScaleButtonNames(dialog, "after the second click", ScaleClick.PLAY);
        assertThat(GuiActionRunner.execute(() -> dialog.target().getSize()))
            .as("the window size after the scale").isEqualTo(windowSize);
        assertThat(instrumentListBoundsIn(dialog))
            .as("the instrument list after the scale").isEqualTo(listBounds);
    }

    @Test
    void testTheScaleButtonKeepsItsPlayingColorAfterAThemeChange() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            var dialog = openInstrumentsTab();
            clickScaleButton(dialog);

            appearance.switchTo(Appearance.DARK);

            assertScaleButtonNames(dialog, "after the theme change", ScaleClick.STOP);
            var playingAtTheChange = captureScaleButton(dialog);

            clickScaleButton(dialog);
            var stopped = captureScaleButton(dialog);
            clickScaleButton(dialog);
            var startedAfterTheChange = captureScaleButton(dialog);

            assertThat(samePixels(startedAfterTheChange, stopped))
                .as("the button looks alike whether the scale plays or not").isFalse();
            assertThat(samePixels(playingAtTheChange, startedAfterTheChange))
                .as("the button looks as it does when the scale starts in the dark theme").isTrue();
        });
    }

    /** Captures the button without the pointer over it, because its hover color hides its background. */
    private BufferedImage captureScaleButton(DialogFixture dialog) {
        app.robot().moveMouse(dialog.list(PreferencesDialog.INSTRUMENT_LIST).target());
        app.robot().waitForIdle();

        return capture(dialog.button(PreferencesDialog.SCALE_BUTTON).target());
    }

    @Test
    void testTheInstrumentsTabStopsTheScore() {
        score.loadFixture(SongFixture.THREE_NOTES);
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();
        var dialog = dialogs.openPreferences();
        assertThat(playback.isPlaying()).as("the score plays before the tab is selected").isTrue();

        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        app.robot().waitForIdle();

        assertThat(playback.isPlaying()).as("the score plays after the tab is selected").isFalse();
    }

    @Test
    void testTheScaleStopsWhenTheUserLeavesItsTabOrClosesTheWindow() {
        var dialog = openInstrumentsTab();
        clickScaleButton(dialog);
        assertThat(playback.isSequencerRunning()).as("the scale plays").isTrue();

        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_GENERAL);
        assertThat(playback.isSequencerRunning()).as("another tab stops the scale").isFalse();

        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        clickScaleButton(dialog);
        assertThat(playback.isSequencerRunning()).as("the scale plays again").isTrue();

        app.robot().close(dialog.target());
        app.robot().waitForIdle();

        assertThat(playback.isSequencerRunning()).as("closing the window stops the scale").isFalse();
    }

    @Test
    void testTheScaleStopsWhenTheUserGoesToAnotherAppAndStaysSilent() {
        var dialog = openInstrumentsTab();
        clickScaleButton(dialog);
        assertThat(playback.isSequencerRunning()).as("the scale plays").isTrue();

        app.whileOtherApplicationIsInFront(playback::awaitSequencerStop);
        app.robot().waitForIdle();

        assertScaleButtonNames(dialog, "after the return", ScaleClick.PLAY);
        app.pause();
        assertThat(playback.isSequencerRunning()).as("the scale stays silent").isFalse();
    }

    private DialogFixture openInstrumentsTab() {
        loadedInstruments();
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);

        return dialog;
    }

    private void clickScaleButton(DialogFixture dialog) {
        dialog.button(PreferencesDialog.SCALE_BUTTON).click();
        app.robot().waitForIdle();
        app.pause();
    }

    private static void assertScaleButtonNames(DialogFixture dialog, String when, ScaleClick click) {
        var label = dialog.label(PreferencesDialog.SCALE_LABEL).target();
        var button = dialog.button(PreferencesDialog.SCALE_BUTTON).target();

        assertThat(GuiActionRunner.execute(label::getText))
            .as("the scale label " + when)
            .isEqualTo(Strings.get(click.labelKey));
        assertThat(GuiActionRunner.execute(() -> button.getToolTipText()))
            .as("the scale tooltip " + when)
            .contains(Strings.get(click.tooltipKey));
    }

    private static Rectangle instrumentListBoundsIn(DialogFixture dialog) {
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST).target();

        return AppDriver.readOnEventThread(
            () -> SwingUtilities.convertRectangle(list.getParent(), list.getBounds(), dialog.target()));
    }

    private static int storedInstrument() {
        return AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.INSTRUMENT).number());
    }

    private void clickAppearance(DialogFixture dialog, Map<Appearance, String> radios, Appearance choice) {
        dialog.radioButton(radios.get(choice)).click();
        appearance.finishTransition();

        assertOnlySelected(dialog, radios, choice);
        assertThat(AppearanceDriver.current()).isEqualTo(choice);
    }

    private static Map<Appearance, String> appearanceRadios() {
        var radios = new EnumMap<Appearance, String>(Appearance.class);
        radios.put(Appearance.SYSTEM, PreferencesDialog.SYSTEM_APPEARANCE_RADIO);
        radios.put(Appearance.LIGHT, PreferencesDialog.LIGHT_APPEARANCE_RADIO);
        radios.put(Appearance.DARK, PreferencesDialog.DARK_APPEARANCE_RADIO);
        return radios;
    }

    private <E extends Enum<E> & PrefsValue> void requireRadiosKeepTheirValues(RadioGroup<E> group) {
        var dialog = dialogs.openPreferences();

        var last = clickEachRadio(dialog, group.radios(), group.key(), group.type());

        app.robot().close(dialog.target());
        app.robot().waitForIdle();
        var reopened = dialogs.openPreferences();

        assertOnlySelected(reopened, group.radios(), last);
    }

    /**
     * Clicks each radio of a group once, in the enum's order, and checks that the click alone
     * selected it, stored its value, and left every other radio of the group unselected. Clicks
     * the last one again, which must keep it selected.
     *
     * @return the value of the radio clicked last
     */
    private <E extends Enum<E> & PrefsValue> E clickEachRadio(
        DialogFixture dialog, Map<E, String> radios, PrefsKey<E> key, Class<E> type
    ) {
        assertThat(radios.keySet()).as("a radio for every " + type.getSimpleName()).containsExactly(type.getEnumConstants());

        E last = null;

        for (var entry : radios.entrySet()) {
            dialog.radioButton(entry.getValue()).click();
            app.robot().waitForIdle();

            assertOnlySelected(dialog, radios, entry.getKey());
            assertThat(GuiActionRunner.execute(() -> Prefs.get(key))).isEqualTo(entry.getKey());
            last = entry.getKey();
        }

        var lastValue = Objects.requireNonNull(last);
        dialog.radioButton(radios.get(lastValue)).click();
        app.robot().waitForIdle();
        assertOnlySelected(dialog, radios, lastValue);

        return lastValue;
    }

    private <E extends Enum<E>> void assertOnlySelected(DialogFixture dialog, Map<E, String> radios, E selected) {
        for (var entry : radios.entrySet()) {
            var radio = dialog.radioButton(entry.getValue()).target();

            assertThat(isSelected(radio::isSelected))
                .as(entry.getValue())
                .isEqualTo(entry.getKey() == selected);
        }
    }

    private static boolean isSelected(Supplier<Boolean> selected) {
        return AppDriver.readOnEventThread(selected::get);
    }

    private static Map<PageModel.Size, String> pageSizeRadios() {
        var radios = new EnumMap<PageModel.Size, String>(PageModel.Size.class);
        radios.put(PageModel.Size.LETTER, PreferencesDialog.LETTER_RADIO);
        radios.put(PageModel.Size.A4, PreferencesDialog.A4_RADIO);
        return radios;
    }

    private static Map<LengthUnit, String> unitRadios() {
        var radios = new EnumMap<LengthUnit, String>(LengthUnit.class);
        radios.put(LengthUnit.INCHES, PreferencesDialog.INCHES_RADIO);
        radios.put(LengthUnit.CENTIMETERS, PreferencesDialog.CENTIMETERS_RADIO);
        return radios;
    }

    private static Map<StartupAction, String> startupActionRadios() {
        var radios = new EnumMap<StartupAction, String>(StartupAction.class);
        radios.put(StartupAction.DO_NOTHING, PreferencesDialog.DO_NOTHING_RADIO);
        radios.put(StartupAction.SHOW_FILE_CHOOSER, PreferencesDialog.SHOW_FILE_CHOOSER_RADIO);
        radios.put(StartupAction.OPEN_MOST_RECENT, PreferencesDialog.OPEN_MOST_RECENT_RADIO);
        return radios;
    }

    private int scoreLeftMarginViewPx() {
        return AppDriver.readOnEventThread(() -> score.scoreView().getInsets().left);
    }

    private static int tempoPosition() {
        return AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PLAYBACK_TEMPO).ordinal());
    }

    private List<JDialog> showingPreferencesWindows() {
        var name = TestNames.of(PreferencesDialog.class);

        return List.copyOf(app.robot().finder().findAll(new GenericTypeMatcher<>(JDialog.class, true) {
            @Override
            protected boolean isMatching(JDialog candidate) {
                return name.equals(candidate.getName());
            }
        }));
    }

    /** What the next click on the scale button does, and the strings that name it. */
    private enum ScaleClick {
        PLAY(Strings.LABEL_PREFS_PLAY_SCALE, Strings.TOOLTIP_PLAY_INSTRUMENT),
        STOP(Strings.LABEL_PREFS_STOP_SCALE, Strings.TOOLTIP_STOP_INSTRUMENT);

        private final String labelKey;
        private final String tooltipKey;

        ScaleClick(String labelKey, String tooltipKey) {
            this.labelKey = labelKey;
            this.tooltipKey = tooltipKey;
        }
    }

    /** A group of radios of the General tab, each selecting one value of {@code type} for {@code key}. */
    private record RadioGroup<E extends Enum<E> & PrefsValue>(
        String name, Map<E, String> radios, PrefsKey<E> key, Class<E> type
    ) {

        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * The first two stops of a slider whose stops are evenly spaced from its minimum. Read it on
     * the event thread.
     */
    private record SliderStops(int first, int second) {

        SliderStops(JSlider slider) {
            this(slider.getMinimum(), slider.getMinimum() + slider.getMajorTickSpacing());
        }
    }
}
