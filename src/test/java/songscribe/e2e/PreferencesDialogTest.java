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
import java.awt.image.BufferedImage;
import java.util.Arrays;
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
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.checks.TestNames;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.layout.PageModel;
import songscribe.lookandfeel.Shade;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.PrefsValue;
import songscribe.prefs.StartupAction;
import songscribe.ui.Appearance;
import songscribe.ui.action.Actions;
import songscribe.ui.action.NewAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.ui.playback.PlaybackController;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.samePixels;

/**
 * The Preferences window's controls along the paths a user takes: a radio click on the General
 * tab, a reopening, a second invocation, a slider drag and the Instruments tab, and the use of the
 * main window while the scale plays.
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
        PrefsKey.LOOP_PLAYBACK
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

    /** A list must have more than one instrument for the stored one to need scrolling to. */
    private static final int MIN_INSTRUMENT_COUNT = 2;

    /** How far right of a note the Preferences window stands, so that it does not cover the note. */
    private static final int NOTE_CLEARANCE_VIEW_PX = 40;

    @BeforeEach
    void rememberPreferences() {
        restorers = AppDriver.readOnEventThread(
            () -> WRITTEN_KEYS.stream().map(PreferencesDialogTest::restorer).toList());
    }

    private static <T> Runnable restorer(PrefsKey<T> key) {
        var value = Prefs.get(key);

        return () -> Prefs.put(key, value);
    }

    @AfterEach
    void stopSoundAndClosePreferences() {
        // Stops the scale as well as the score.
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
    void testInvokingPreferencesWhileTheWindowIsOpenShowsNoSecondWindow() {
        var dialog = dialogs.openPreferences();

        GuiActionRunner.execute(() -> Actions.PREFERENCES_ACTION.open());
        app.robot().waitForIdle();

        assertThat(showingPreferencesWindows()).singleElement().isSameAs(dialog.target());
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
    void testTheDurationSliderHasOneStopForEachNoteDurationWithItsLabel() {
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.DURATION_SLIDER).target();

        assertThat(GuiActionRunner.execute(() -> tickLabels(slider)))
            .containsExactlyElementsOf(
                Arrays.stream(PlaybackNoteDuration.values()).map(PlaybackNoteDuration::label).toList());
    }

    @Test
    void testADragLandingOnAStopChangesTheSetting() {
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

        assertThat(tempoPosition()).as("the drag landing on a stop changes the setting").isEqualTo(target);

        GuiActionRunner.execute(() -> slider.setValueIsAdjusting(false));
    }

    @Test
    void testTheTempoSliderHasOneLabeledStopForEachPlaybackTempoAndStoresIt() {
        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER).target();

        assertThat(GuiActionRunner.execute(() -> tickLabels(slider)))
            .containsExactlyElementsOf(Arrays.stream(PlaybackTempo.values()).map(PlaybackTempo::label).toList());

        for (var tempo : PlaybackTempo.values()) {
            GuiActionRunner.execute(() -> slider.setValue(tempo.ordinal()));
            app.robot().waitForIdle();

            assertThat(tempoPosition()).as("the stop for " + tempo).isEqualTo(tempo.ordinal());
        }
    }

    @Test
    void testTheInstrumentsTabShowsTheStoredInstrumentSelectedAndScrolledIntoView() {
        var instruments = loadedInstruments();
        var lastRow = instruments.size() - 1;
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.INSTRUMENT, instruments.get(lastRow).program()));

        var dialog = dialogs.openPreferences();
        dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST).target();

        assertThat(GuiActionRunner.execute(list::getSelectedIndex)).isEqualTo(lastRow);
        assertThat(GuiActionRunner.execute(() -> list.getVisibleRect().contains(list.getCellBounds(lastRow, lastRow))))
            .as("the stored instrument's row is in view")
            .isTrue();
    }

    @Test
    void testAClickOnAnInstrumentStoresItAndTheScalePlaysOnIt() {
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

        dialog.button(PreferencesDialog.SCALE_BUTTON).click();
        playback.awaitSequencerStop();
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
        assertScaleLabel(dialog, "before the first click", Strings.LABEL_PREFS_PLAY_SCALE);
        var windowSize = GuiActionRunner.execute(() -> dialog.target().getSize());
        var listBounds = instrumentListBoundsIn(dialog);

        clickScaleButton(dialog);

        assertScaleLabel(dialog, "while the scale plays", Strings.LABEL_PREFS_STOP_SCALE);
        assertThat(GuiActionRunner.execute(() -> dialog.target().getSize()))
            .as("the window size while the scale plays").isEqualTo(windowSize);
        assertThat(instrumentListBoundsIn(dialog))
            .as("the instrument list while the scale plays").isEqualTo(listBounds);

        clickScaleButton(dialog);

        assertScaleLabel(dialog, "after the second click", Strings.LABEL_PREFS_PLAY_SCALE);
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

            assertScaleLabel(dialog, "after the theme change", Strings.LABEL_PREFS_STOP_SCALE);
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
    void testPlayAndANewSongEachStopTheScaleWhilePreferencesHasTheFocus() {
        score.loadFixture(SongFixture.THREE_NOTES);
        playback.loopPlayback();
        var dialog = openInstrumentsTab();

        // By its shortcut, because a click on its toolbar button takes the focus from Preferences.
        requireCommandStopsTheScale(dialog, "Play", () -> app.pressShortcut(PlaybackController.PLAY_STOP_ACTION));
        playback.awaitPlaybackStart();
        playback.stopPlayback();

        requireCommandStopsTheScale(
            dialog, "File > New",
            () -> app.clickMenuItem("File > New", item -> item.getAction() instanceof NewAction));
    }

    @Test
    void testAClickOnTheScaleButtonStopsTheScoreAndPlaysTheScale() {
        score.loadFixture(SongFixture.THREE_NOTES);
        playback.loopPlayback();
        var dialog = openInstrumentsTab();
        app.pressShortcut(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();

        clickScaleButton(dialog);

        assertThat(playback.isPlaying()).as("the score plays after the click").isFalse();
        assertScaleLabel(dialog, "after the click", Strings.LABEL_PREFS_STOP_SCALE);
    }

    @Test
    void testOneClickInTheScoreStopsTheScaleAndSelectsTheNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        // Preferences can cover the button of the mode.
        score.enterSelectMode();
        var note = fixture.at(Place.FIRST_NOTE);
        var notePoint = score.elementScreenPoint(note);
        var dialog = openInstrumentsTab();
        var openedAt = AppDriver.readOnEventThread(() -> dialog.target().getLocation());

        try {
            dialog.moveTo(new Point(notePoint.x + NOTE_CLEARANCE_VIEW_PX, openedAt.y));
            clickScaleButton(dialog);
            assertScaleLabel(dialog, "before the click on the note", Strings.LABEL_PREFS_STOP_SCALE);

            app.clickAt(notePoint);

            var selection = score.selection();
            assertThat(selection).as("the click selects").isNotNull();
            assertThat(selection.range())
                .as("the click selects the note alone")
                .isEqualTo(ElementRange.single(note.elementIndex()));
            assertScaleLabel(dialog, "after the click on the note", Strings.LABEL_PREFS_PLAY_SCALE);
        } finally {
            // The window reopens where it was closed, also for a later method.
            dialog.moveTo(openedAt);
        }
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

    private void requireCommandStopsTheScale(DialogFixture dialog, String name, Runnable command) {
        clickScaleButton(dialog);
        assertScaleLabel(dialog, "before " + name, Strings.LABEL_PREFS_STOP_SCALE);

        command.run();
        app.robot().waitForIdle();

        assertScaleLabel(dialog, "after " + name, Strings.LABEL_PREFS_PLAY_SCALE);

        // The loss of the focus also stops the scale, and would hide a command that does not.
        assertThat(AppDriver.readOnEventThread(dialog.target()::isFocused))
            .as("Preferences has the focus after " + name)
            .isTrue();
    }

    private static void assertScaleLabel(DialogFixture dialog, String when, String expectedKey) {
        var label = dialog.label(PreferencesDialog.SCALE_LABEL).target();

        assertThat(GuiActionRunner.execute(label::getText))
            .as("the scale label " + when)
            .isEqualTo(Strings.get(expectedKey));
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

    /** The label of each stop, from the slider's minimum up, {@code null} for an unmarked one. Read it on the event thread. */
    private static List<@Nullable String> tickLabels(JSlider slider) {
        var labels = slider.getLabelTable();

        return IntStream.iterate(
                slider.getMinimum(),
                stop -> stop <= slider.getMaximum(),
                stop -> stop + slider.getMajorTickSpacing())
            .<@Nullable String>mapToObj(stop -> labels.get(stop) instanceof JLabel label ? label.getText() : null)
            .toList();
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
