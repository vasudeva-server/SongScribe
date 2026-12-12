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

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JSlider;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.checks.TestNames;
import songscribe.layout.PageModel;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.PrefsValue;
import songscribe.prefs.StartupAction;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Preferences window's controls along the paths a user takes: a radio click on the General
 * tab, a reopening, a second invocation, a slider drag and the Instruments tab. No test clicks an
 * appearance radio, because a theme switch retints the whole application under the other tests.
 * <p>
 * Every key a test writes is reset after the class, because every later e2e class in the JVM
 * reads the same preferences store.
 */
class PreferencesDialogTest extends E2ETest {

    private static final List<PrefsKey> WRITTEN_KEYS = List.of(
        PrefsKey.PAGE_SIZE,
        PrefsKey.UNITS,
        PrefsKey.STARTUP_ACTION,
        PrefsKey.PLAY_INSERTED_NOTE,
        PrefsKey.PLAY_SELECTED_NOTE,
        PrefsKey.PLAYBACK_NOTE_DURATION,
        PrefsKey.PLAYBACK_VOLUME,
        PrefsKey.PLAYBACK_TEMPO,
        PrefsKey.INSTRUMENT
    );

    private static final List<String> PLAY_SLIDERS = List.of(
        PreferencesDialog.DURATION_SLIDER,
        PreferencesDialog.VOLUME_SLIDER,
        PreferencesDialog.TEMPO_SLIDER
    );

    private static final List<String> PLAY_CHECKS = List.of(
        PreferencesDialog.PLAY_INSERTED_NOTE_CHECK,
        PreferencesDialog.PLAY_SELECTED_NOTE_CHECK
    );

    /** A list must have more than one instrument for the stored one to need scrolling to. */
    private static final int MIN_INSTRUMENT_COUNT = 2;

    @AfterEach
    void closePreferences() {
        for (var dialog : showingPreferencesWindows()) {
            robot.close(dialog);
        }

        robot.waitForIdle();
    }

    @AfterAll
    void resetWrittenPrefs() {
        GuiActionRunner.execute(() -> WRITTEN_KEYS.forEach(Prefs::reset));
    }

    @Test
    void testEachGeneralRadioSelectsOnOneClickAndKeepsItsValueAfterReopening() {
        var dialog = openPreferences();

        var lastPageSize = clickEachRadio(dialog, pageSizeRadios(), PrefsKey.PAGE_SIZE, PageModel.Size.class);
        var lastUnit = clickEachRadio(dialog, unitRadios(), PrefsKey.UNITS, LengthUnit.class);
        var lastStartupAction = clickEachRadio(dialog, startupActionRadios(), PrefsKey.STARTUP_ACTION, StartupAction.class);

        robot.close(dialog.target());
        robot.waitForIdle();
        var reopened = openPreferences();

        assertOnlySelected(reopened, pageSizeRadios(), lastPageSize);
        assertOnlySelected(reopened, unitRadios(), lastUnit);
        assertOnlySelected(reopened, startupActionRadios(), lastStartupAction);
    }

    @Test
    void testAPageSizeChangeLaysOutTheOpenScoreAgain() {
        var dialog = openPreferences();

        dialog.radioButton(PreferencesDialog.LETTER_RADIO).click();
        robot.waitForIdle();
        var letterMarginPx = scoreLeftMarginPx();

        dialog.radioButton(PreferencesDialog.A4_RADIO).click();
        robot.waitForIdle();

        assertThat(scoreLeftMarginPx())
            .as("the narrower A4 page centers the line with a smaller margin, with the window still open")
            .isLessThan(letterMarginPx);
    }

    @Test
    void testInvokingPreferencesWhileTheWindowIsOpenShowsNoSecondWindow() {
        var dialog = openPreferences();

        GuiActionRunner.execute(this::invokeFromTheMenu);
        robot.waitForIdle();

        assertThat(showingPreferencesWindows()).singleElement().isSameAs(dialog.target());
    }

    @Test
    void testEveryPlayControlShowsItsStoredValueAfterReopening() {
        var dialog = openPreferences();
        selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);

        var shownValues = new HashMap<String, Object>();

        for (var name : PLAY_CHECKS) {
            var check = dialog.checkBox(name);
            check.click();
            shownValues.put(name, isSelected(() -> check.target().isSelected()));
        }

        for (var name : PLAY_SLIDERS) {
            var slider = dialog.slider(name);
            var target = slider.target();
            var stop = Objects.requireNonNull(GuiActionRunner.execute(
                () -> target.getValue() == target.getMinimum() ? target.getMaximum() : target.getMinimum()));
            slider.slideTo(stop);
            robot.waitForIdle();
            shownValues.put(name, stop);
        }

        robot.close(dialog.target());
        robot.waitForIdle();
        var reopened = openPreferences();
        selectTab(reopened, Strings.LABEL_PREFS_TAB_PLAY);

        for (var name : PLAY_CHECKS) {
            var check = reopened.checkBox(name).target();
            assertThat(isSelected(check::isSelected)).as(name).isEqualTo(shownValues.get(name));
        }

        for (var name : PLAY_SLIDERS) {
            var slider = reopened.slider(name).target();
            assertThat(GuiActionRunner.execute(slider::getValue)).as(name).isEqualTo(shownValues.get(name));
        }
    }

    @Test
    void testTheDurationSliderHasOneStopForEachNoteDurationWithItsLabel() {
        var dialog = openPreferences();
        selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.DURATION_SLIDER).target();

        assertThat(GuiActionRunner.execute(() -> tickLabels(slider)))
            .containsExactlyElementsOf(
                Arrays.stream(PlaybackNoteDuration.values()).map(PlaybackNoteDuration::label).toList());
    }

    @Test
    void testADragLandingOnAStopChangesTheSetting() {
        var dialog = openPreferences();
        selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER).target();

        var stored = tempoPosition();
        var stops = Objects.requireNonNull(GuiActionRunner.execute(() -> new SliderStops(slider)));
        var target = stored == stops.first() ? stops.second() : stops.first();

        GuiActionRunner.execute(() -> {
            slider.setValueIsAdjusting(true);
            slider.setValue(target);
        });
        robot.waitForIdle();

        assertThat(tempoPosition()).as("the drag landing on a stop changes the setting").isEqualTo(target);

        GuiActionRunner.execute(() -> slider.setValueIsAdjusting(false));
    }

    @Test
    void testTheTempoSliderHasOneLabeledStopForEachPlaybackTempoAndStoresIt() {
        var dialog = openPreferences();
        selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
        var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER).target();

        assertThat(GuiActionRunner.execute(() -> tickLabels(slider)))
            .containsExactlyElementsOf(Arrays.stream(PlaybackTempo.values()).map(PlaybackTempo::label).toList());

        for (var tempo : PlaybackTempo.values()) {
            GuiActionRunner.execute(() -> slider.setValue(tempo.ordinal()));
            robot.waitForIdle();

            assertThat(tempoPosition()).as("the stop for " + tempo).isEqualTo(tempo.ordinal());
        }
    }

    @Test
    void testTheInstrumentsTabShowsTheStoredInstrumentSelectedAndScrolledIntoView() throws InterruptedException {
        openMidi();
        var state = GuiActionRunner.execute(() -> MidiController.instruments().get());
        assertThat(state).as("the synthesizer loaded its instruments").isInstanceOf(InstrumentState.Loaded.class);
        var instruments = ((InstrumentState.Loaded) Objects.requireNonNull(state)).instruments();
        assertThat(instruments).hasSizeGreaterThanOrEqualTo(MIN_INSTRUMENT_COUNT);

        var lastRow = instruments.size() - 1;
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.INSTRUMENT, instruments.get(lastRow).program()));

        var dialog = openPreferences();
        selectTab(dialog, Strings.LABEL_PREFS_TAB_INSTRUMENTS);
        var list = dialog.list(PreferencesDialog.INSTRUMENT_LIST).target();

        assertThat(GuiActionRunner.execute(list::getSelectedIndex)).isEqualTo(lastRow);
        assertThat(GuiActionRunner.execute(() -> list.getVisibleRect().contains(list.getCellBounds(lastRow, lastRow))))
            .as("the stored instrument's row is in view")
            .isTrue();
    }

    /**
     * Clicks the Preferences item of the menu bar. On macOS the item is in the application menu,
     * which is native and out of the robot's reach, so the action runs as that menu's handler runs
     * it.
     */
    private void invokeFromTheMenu() {
        var item = findMenuItemForAction(null, Actions.PREFERENCES_ACTION);

        if (item != null) {
            item.doClick();
        } else {
            Actions.PREFERENCES_ACTION.open();
        }
    }

    private DialogFixture openPreferences() {
        return awaitDialog(() -> Actions.PREFERENCES_ACTION.open(), PreferencesDialog.class);
    }

    /**
     * Clicks each radio of a group once, in the enum's order, and checks that the click alone
     * selected it, stored its value, and left every other radio of the group unselected. Clicks
     * the last one again, which must keep it selected.
     *
     * @return the value of the radio clicked last
     */
    private <E extends Enum<E> & PrefsValue> E clickEachRadio(
        DialogFixture dialog, Map<E, String> radios, PrefsKey key, Class<E> type
    ) {
        assertThat(radios.keySet()).as("a radio for every " + type.getSimpleName()).containsExactly(type.getEnumConstants());

        E last = null;

        for (var entry : radios.entrySet()) {
            dialog.radioButton(entry.getValue()).click();
            robot.waitForIdle();

            assertOnlySelected(dialog, radios, entry.getKey());
            assertThat(GuiActionRunner.execute(() -> Prefs.getChoice(key, type))).isEqualTo(entry.getKey());
            last = entry.getKey();
        }

        var lastValue = Objects.requireNonNull(last);
        dialog.radioButton(radios.get(lastValue)).click();
        robot.waitForIdle();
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
        return Boolean.TRUE.equals(GuiActionRunner.execute(selected::get));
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

    private int scoreLeftMarginPx() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> scoreView().getInsets().left));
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
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> Prefs.getChoice(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.class).ordinal()));
    }

    private List<JDialog> showingPreferencesWindows() {
        var name = TestNames.of(PreferencesDialog.class);

        return List.copyOf(robot.finder().findAll(new GenericTypeMatcher<>(JDialog.class, true) {
            @Override
            protected boolean isMatching(JDialog candidate) {
                return name.equals(candidate.getName());
            }
        }));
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
