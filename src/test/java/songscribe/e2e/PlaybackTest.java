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

import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.e2e.SongFixture.Place;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.action.PreferenceToggleAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PreviewRecorder;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The playback toolbar and what playback does to the rest of the application.
 * <p>
 * The Play button starts the song at the selection, and a preference changed while the song plays
 * applies to it. The Loop and Play with Repeats buttons each toggle their selected state. While the
 * song's repeats are unbalanced, Play with repeats disables
 * the Play button, whose tooltip gives the reason; which rule blocks playback is a declaration in
 * {@link songscribe.lint.LintRule}. A command that the score refuses on the current selection stays
 * disabled when playback ends, since playback disables every command here and its end recomputes
 * them all. While the song plays, a double-click on the title opens no dialog. What the sequence holds
 * for a song is unit-tested in {@code songscribe.midi}.
 */
class PlaybackTest extends E2ETest {

    private final PlaybackDriver playback = new PlaybackDriver();
    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final Map<PrefsKey<Boolean>, Boolean> startValues = new HashMap<>();
    private PlaybackTempo startTempo;

    /**
     * @param action answers the action, which exists only once the frame is built
     * @param key    the preference that the action stores
     */
    private record ToggleCase(String description, Supplier<PreferenceToggleAction> action, PrefsKey<Boolean> key) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ToggleCase> toggleCases() {
        return Stream.of(
            new ToggleCase("loop playback", () -> PlaybackController.LOOP_PLAYBACK_ACTION, PrefsKey.LOOP_PLAYBACK),
            new ToggleCase(
                "play with repeats", () -> PlaybackController.PLAY_WITH_REPEATS_ACTION, PrefsKey.PLAY_WITH_REPEATS));
    }

    @BeforeEach
    void rememberPreferences() {
        toggleCases().forEach(testCase ->
            startValues.put(testCase.key(), AppDriver.readOnEventThread(() -> Prefs.get(testCase.key()))));
        startTempo = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PLAYBACK_TEMPO));
    }

    @AfterEach
    void stopAndRestoreThePreferences() {
        playback.stopPlayback();
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAYBACK_TEMPO, startTempo));
        startValues.forEach((key, value) -> {
            var action = toggleCases().filter(testCase -> testCase.key() == key).findFirst().orElseThrow().action().get();

            GuiActionRunner.execute(() -> {
                Prefs.put(key, value);
                action.setSelected(value);
            });
        });
    }

    @Test
    void testPlayStartsAtTheSelectedNoteAndStopsAtTheEndOfTheSong() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var second = SongFixture.THREE_NOTES.at(Place.SECOND_NOTE);
        score.selectNote(second);
        var sequenceBefore = playback.sequence();

        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        // The song is short enough to end before a check that it plays, so the new sequence is
        // what shows that playback started.
        playback.awaitPlaybackStop();
        assertThat(playback.sequence()).as("the click starts a playback").isNotNull().isNotSameAs(sequenceBefore);
        assertThat(playback.firstReachedElement())
            .as("the first element that plays")
            .isEqualTo(second);
    }

    /** Both keys are sent in one event, so the first preview cannot run out between them. */
    @Test
    void testThePreviewOfANewPitchEndsTheEarlierOne() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var playsSelectedNote = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PLAY_SELECTED_NOTE));
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAY_SELECTED_NOTE, true));

        try {
            score.selectNote(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE));
            var up = KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0);

            var sent = AppDriver.readOnEventThread(() -> {
                var scoreView = score.scoreView();
                var recorder = PreviewRecorder.install();

                try {
                    app.sendKey(scoreView, up);
                    app.sendKey(scoreView, up);
                    return recorder.sent();
                } finally {
                    recorder.close();
                }
            });

            assertThat(sent).extracting(PreviewRecorder.Sent::kind).containsExactly(
                PreviewRecorder.Kind.NOTE_ON, PreviewRecorder.Kind.NOTE_OFF, PreviewRecorder.Kind.NOTE_ON);
            var first = sent.getFirst().pitch();
            assertThat(sent.get(1).pitch()).as("the note that ends").isEqualTo(first);
            assertThat(sent.getLast().pitch()).as("the note that sounds now").isNotEqualTo(first);
        } finally {
            GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAY_SELECTED_NOTE, playsSelectedNote));
        }
    }

    @Test
    void testADoubleClickOnTheTitleDuringPlaybackOpensNoDialog() {
        score.loadFixture(SongFixture.TITLE_AND_SUBTITLE);
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();

        app.doubleClickAt(score.titleScreenPoint(TitleKind.TITLE));

        assertThat(dialogs.showingDialogs()).as("no dialog opens").isEmpty();
        assertThat(playback.isPlaying()).as("the song plays on").isTrue();
    }

    @Test
    void testASelectedMarkIsDrawnInThePlayingColorWhileItsNotePlays() {
        score.loadFixture(SongFixture.DECORATED_NOTES);
        var note = SongFixture.DECORATED_NOTES.at(Place.FERMATA_NOTE);
        var fermata = hitRegions.attachmentTarget(note, AttachmentKind.FERMATA);
        hitRegions.selectDecoration(note.lineIndex(), fermata);
        var markBox = hitRegions.boundsInLine(note.lineIndex(), fermata);
        var selectionColor = AppDriver.readOnEventThread(ScoreColors::getSelectionColor);
        var playingColor = AppDriver.readOnEventThread(ScoreColors::getPlayingNoteColor);
        var selected = PixelCapture.capture(
            AppDriver.readOnEventThread(() -> score.lineComponentOf(note.lineIndex())));
        assertThat(PixelCapture.containsColor(selected, markBox, selectionColor))
            .as("the fermata is drawn selected before playback").isTrue();
        // Without a loop the note can stop sounding before the line is read.
        playback.loopPlayback();

        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        var playing = playback.readWhilePlaying(score, note, "the note of the fermata",
            () -> PixelCapture.capture(score.lineComponentOf(note.lineIndex())));

        assertThat(hitRegions.selectedTarget()).as("the fermata stays selected").isEqualTo(fermata);
        assertThat(PixelCapture.containsColor(playing, markBox, playingColor))
            .as("the fermata is drawn in the playing color").isTrue();
        assertThat(PixelCapture.containsColor(playing, markBox, selectionColor))
            .as("the fermata is not drawn in the selection color").isFalse();
    }

    @Test
    void testATempoChosenInThePreferencesAppliesToTheSongThatPlays() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        score.deselectAll();
        // Without a loop the song can end during the steps in Preferences, on a slow machine or in
        // the slow mode of the suite.
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();
        var tempoBefore = playback.firstTempo();

        var dialog = dialogs.openPreferences();

        try {
            dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
            var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER);
            slider.slideTo(AppDriver.readOnEventThread(slider.target()::getMinimum));
            app.robot().waitForIdle();

            assertThat(playback.isPlaying()).as("the song plays on").isTrue();
            assertThat(playback.firstTempo()).as("the tempo of the song that plays").isNotEqualTo(tempoBefore);
        } finally {
            close(dialog);
        }
    }

    private void close(DialogFixture dialog) {
        app.robot().close(dialog.target());
        app.robot().waitForIdle();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void testTheButtonTogglesItsSelectedState(ToggleCase testCase) {
        score.loadFixture(SongFixture.THREE_NOTES);

        var action = testCase.action().get();
        var before = AppDriver.readOnEventThread(action::isSelected);
        assertThat(app.isEnabled(action)).as("the button is enabled").isTrue();

        app.clickToolbarButton(action);

        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("the click toggles the button").isEqualTo(!before);
    }

    @Test
    void testThePlayButtonShowsTheStopSignWhileTheSongPlays() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var button = app.requireButtonOf(PlaybackController.PLAY_STOP_ACTION);
        var playSign = AppDriver.readOnEventThread(button::getText);

        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        var signWhilePlaying = AppDriver.readOnEventThread(button::getText);
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        assertThat(signWhilePlaying).as("the button shows another sign while the song plays").isNotEqualTo(playSign);
        assertThat(AppDriver.readOnEventThread(button::getText))
            .as("the button shows the play sign again after Stop").isEqualTo(playSign);
    }

    @Test
    void testBalancedRepeatsGiveThePlayTooltip() {
        playWithRepeats();
        score.loadFixture(SongFixture.THREE_NOTES);

        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION))
            .as("balanced repeats leave Play enabled").isTrue();
        assertThat(playButtonToolTip()).as("with balanced repeats")
            .contains(Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP))
            .doesNotContain(Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP));
    }

    @Test
    void testUnbalancedRepeatsDisablePlayAndItsTooltipGivesTheReason() {
        playWithRepeats();
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION))
            .as("unbalanced repeats disable Play").isFalse();
        assertThat(playButtonToolTip()).as("with unbalanced repeats")
            .contains(Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP))
            .doesNotContain(Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP));
    }

    @Test
    void testTogglingPlayWithRepeatsOnASongWithUnbalancedRepeatsDisablesAndEnablesPlay() {
        var playWithRepeats = PlaybackController.PLAY_WITH_REPEATS_ACTION;
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.PLAY_WITH_REPEATS, false);
            playWithRepeats.setSelected(false);
        });
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("without repeats").isTrue();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("with repeats").isFalse();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("without repeats again").isTrue();
    }

    /** Unbalanced repeats block only a playback that plays the repeats. */
    private static void playWithRepeats() {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAY_WITH_REPEATS, true));
    }

    private String playButtonToolTip() {
        var button = app.requireButtonOf(PlaybackController.PLAY_STOP_ACTION);

        return String.valueOf(GuiActionRunner.execute(() -> {
            return button.getToolTipText();
        }));
    }

    @Test
    void testEachCommandHasTheSameStateOnTheRunOfNotesAfterPlaybackAsBefore() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);

        // A run of half notes on different pitches takes no beam and no tie.
        score.selectRange(
            SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE),
            SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE));
        var onTheRun = enabledStates();
        assertThat(onTheRun)
            .containsEntry(AppDriver.commandOf(Actions.FLIP_STEM_DIRECTION_ACTION), true)
            .containsEntry(AppDriver.commandOf(Actions.TOGGLE_BEAM_ACTION), false)
            .containsEntry(AppDriver.commandOf(Actions.TOGGLE_TIE_ACTION), false);
        assertThat(Actions.TUPLET_ACTIONS).as("the run takes some tuplet grades and not others")
            .anyMatch(app::isEnabled)
            .anyMatch(action -> !app.isEnabled(action));
        playAndStop();
        assertThat(enabledStates()).as("on the run, after playback").isEqualTo(onTheRun);
    }

    @Test
    void testEachCommandHasTheSameStateOnTheRestAfterPlaybackAsBefore() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);

        // A rest has no stem, and the song's first element takes no tempo change or beat change.
        var rest = SongFixture.REST_AND_HALF_NOTES.at(Place.REST);
        score.selectNote(rest);
        var onTheRest = enabledStates();
        assertThat(onTheRest)
            .containsEntry(AppDriver.commandOf(Actions.FLIP_STEM_DIRECTION_ACTION), false)
            .containsEntry(AppDriver.commandOf(Actions.TEMPO_CHANGE_ACTION), false)
            .containsEntry(AppDriver.commandOf(Actions.BEAT_CHANGE_ACTION), false);
        playAndStop();
        assertThat(GuiActionRunner.execute(() -> score.scoreView().getSingleSelectedElement()))
            .as("the rest is still selected")
            .isSameAs(GuiActionRunner.execute(() -> score.song().elementAt(rest)));
        assertThat(enabledStates()).as("on the rest, after playback").isEqualTo(onTheRest);
    }

    @Test
    void testTheModeButtonAndItsShortcutAreOffDuringPlayback() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        try {
            playback.awaitPlaybackStart();
            assertThat(score.isModeCycleButtonEnabled()).as("the mode button during playback").isFalse();
            assertThat(app.isEnabled(Actions.CYCLE_MODE_ACTION)).as("the mode shortcut during playback").isFalse();
        } finally {
            playback.stopPlayback();
        }

        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
        assertThat(score.isModeCycleButtonEnabled()).as("the mode button after playback").isTrue();
        assertThat(app.isEnabled(Actions.CYCLE_MODE_ACTION)).as("the mode shortcut after playback").isTrue();
    }

    private void playAndStop() {
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        try {
            playback.awaitPlaybackStart();
            assertThat(enabledStates()).as("playback disables every command").doesNotContainValue(true);
        } finally {
            playback.stopPlayback();
        }

        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
    }

    /** Whether each command is enabled, by its action command. */
    private static Map<String, Boolean> enabledStates() {
        return AppDriver.readOnEventThread(() -> {
            var states = new LinkedHashMap<String, Boolean>();

            commands().forEach(action -> states.put(AppDriver.commandOf(action), action.isEnabled()));

            return states;
        });
    }

    private static Stream<UIAction> commands() {
        return Stream.concat(
            Stream.of(
                Actions.TOGGLE_BEAM_ACTION,
                Actions.TOGGLE_TIE_ACTION,
                Actions.FLIP_STEM_DIRECTION_ACTION,
                Actions.AUTO_STEM_DIRECTION_ACTION,
                Actions.TEMPO_CHANGE_ACTION,
                Actions.BEAT_CHANGE_ACTION),
            Actions.TUPLET_ACTIONS.stream());
    }
}
