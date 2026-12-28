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
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The playback toolbar and what playback does to the rest of the application.
 * <p>
 * The Play button plays the song to its end, with a note selected it starts at that note, and the
 * song plays on when a preference changes.While the song's repeats are unbalanced, Play with repeats disables the Play
 * button, whose tooltip gives the reason; which rule blocks playback is a declaration in
 * {@link songscribe.lint.LintRule}. A command that the selection refuses is still disabled after
 * playback, and one that it accepts is enabled again. The selection is the same after playback
 * stops. While the song plays, a double-click on the title opens no dialog, an arrow key moves no
 * note, and Save and Save As are disabled. What the sequence holds for a song is unit-tested in
 * {@code songscribe.midi}.
 */
class PlaybackTest extends E2ETest {

    private final PlaybackDriver playback = new PlaybackDriver();
    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private boolean wasLoopSelected;
    private boolean wasPlayWithRepeatsSelected;
    private PlaybackTempo startTempo;

    @BeforeEach
    void rememberPreferences() {
        wasLoopSelected = AppDriver.readOnEventThread(PlaybackController.LOOP_PLAYBACK_ACTION::isSelected);
        wasPlayWithRepeatsSelected =
            AppDriver.readOnEventThread(PlaybackController.PLAY_WITH_REPEATS_ACTION::isSelected);
        startTempo = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PLAYBACK_TEMPO));
    }

    @AfterEach
    void stopAndRestoreThePreferences() {
        playback.stopPlayback();
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.PLAYBACK_TEMPO, startTempo);
            PlaybackController.LOOP_PLAYBACK_ACTION.setSelected(wasLoopSelected);
            PlaybackController.PLAY_WITH_REPEATS_ACTION.setSelected(wasPlayWithRepeatsSelected);
        });
    }

    @Test
    void testPlayWithANoteSelectedStopsAtTheEndOfTheSong() {
        // Its half notes last long enough to see that playback started.
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        score.selectNote(SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE));

        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        playback.awaitPlaybackStart();
        playback.awaitPlaybackStop();
    }

    @Test
    void testPlayWithANoteSelectedStartsAtThatNote() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var selected = SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE);
        score.selectNote(selected);
        // The slowest tempo keeps the first note lit long enough to be the one that is read.
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.PERCENT_50));

        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        assertThat(playback.firstPlayingNoteIndex(score, selected.lineIndex()))
            .as("the index of the first note that plays")
            .isEqualTo(selected.elementIndex());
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
    void testTheSongPlaysOnWhenAnotherTempoIsChosenInThePreferences() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        score.deselectAll();
        // Without a loop the song can end during the steps in Preferences, on a slow machine or in
        // the slow mode of the suite.
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();

        var dialog = dialogs.openPreferences();

        try {
            dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
            var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER);
            slider.slideTo(AppDriver.readOnEventThread(slider.target()::getMinimum));
            app.robot().waitForIdle();

            assertThat(playback.isPlaying()).as("the song plays on").isTrue();
        } finally {
            close(dialog);
        }
    }

    private void close(DialogFixture dialog) {
        app.robot().close(dialog.target());
        app.robot().waitForIdle();
    }

    @Test
    void testThePlayButtonShowsTheStopSignWhileTheSongPlays() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var button = app.requireButtonOf(PlaybackController.PLAY_STOP_ACTION);
        var playSign = AppDriver.readOnEventThread(button::getText);
        // Without a loop the song can end before the second click, which then starts it again.
        playback.loopPlayback();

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
        GuiActionRunner.execute(() -> playWithRepeats.setSelected(false));
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("without repeats").isTrue();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("with repeats").isFalse();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackController.PLAY_STOP_ACTION)).as("without repeats again").isTrue();
    }

    /** Unbalanced repeats block only a playback that plays the repeats. */
    private static void playWithRepeats() {
        GuiActionRunner.execute(() -> PlaybackController.PLAY_WITH_REPEATS_ACTION.setSelected(true));
    }

    private String playButtonToolTip() {
        var button = app.requireButtonOf(PlaybackController.PLAY_STOP_ACTION);

        return String.valueOf(GuiActionRunner.execute(() -> {
            return button.getToolTipText();
        }));
    }

    @Test
    void testAfterPlaybackACommandThatTheSelectionRefusesIsDisabledAndOneThatItAcceptsIsEnabled() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);

        // A run of half notes on different pitches takes no beam and no tie.
        score.selectRange(
            SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE),
            SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE));
        var onTheRun = enabledStatesOfCommandsOnTheSelection();
        assertThat(onTheRun)
            .containsEntry(AppDriver.commandOf(Actions.FLIP_STEM_DIRECTION_ACTION), true)
            .containsEntry(AppDriver.commandOf(Actions.TOGGLE_BEAM_ACTION), false)
            .containsEntry(AppDriver.commandOf(Actions.TOGGLE_TIE_ACTION), false);
        assertThat(Actions.TUPLET_ACTIONS).as("the run takes some tuplet grades and not others")
            .anyMatch(app::isEnabled)
            .anyMatch(action -> !app.isEnabled(action));
        playAndStop();
        assertThat(enabledStatesOfCommandsOnTheSelection()).as("on the run, after playback").isEqualTo(onTheRun);
    }

    @Test
    void testTheSelectedRestIsStillSelectedAfterPlaybackStops() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var rest = SongFixture.REST_AND_HALF_NOTES.at(Place.REST);
        score.selectNote(rest);

        playAndStop();

        assertThat(GuiActionRunner.execute(() -> score.scoreView().getSingleSelectedElement()))
            .as("the rest is still selected")
            .isSameAs(GuiActionRunner.execute(() -> score.song().elementAt(rest)));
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

    @Test
    void testAnArrowKeyMovesNoNoteDuringPlayback() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var note = SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(note);
        var start = staffPositionOf(note);
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        try {
            playback.awaitPlaybackStart();
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0));

            assertThat(staffPositionOf(note)).as("the note does not move").isEqualTo(start);
        } finally {
            playback.stopPlayback();
        }

        assertThat(new UndoDriver(score).canUndo()).as("there is no undo step").isFalse();
    }

    private StaffPosition staffPositionOf(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> ((NoteElement) score.song().elementAt(location)).getStaffPosition());
    }

    @Test
    void testSaveAndSaveAsAreDisabledWhileASongThatHasAFilePlays(@TempDir Path directory) {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES, directory.resolve("played.musicxml").toFile());

        try {
            assertThat(isFileMenuItemEnabled(SaveAction.class)).as("Save before playback").isTrue();
            playback.loopPlayback();
            app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
            playback.awaitPlaybackStart();

            assertThat(isFileMenuItemEnabled(SaveAction.class)).as("Save during playback").isFalse();
            assertThat(isFileMenuItemEnabled(SaveAsAction.class)).as("Save As during playback").isFalse();

            playback.stopPlayback();
            playback.awaitPlaybackStop();
            app.robot().waitForIdle();
            assertThat(isFileMenuItemEnabled(SaveAction.class)).as("Save after playback").isTrue();
        } finally {
            playback.stopPlayback();
            app.forgetCurrentFile();
        }
    }

    private boolean isFileMenuItemEnabled(Class<? extends UIAction> actionClass) {
        return app.isMenuItemEnabled(actionClass.getSimpleName(), item -> actionClass.isInstance(item.getAction()));
    }

    private void playAndStop() {
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        try {
            playback.awaitPlaybackStart();
            assertThat(enabledStatesOfCommandsOnTheSelection())
                .as("playback disables each command on the selection").doesNotContainValue(true);
        } finally {
            playback.stopPlayback();
        }

        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
    }

    /** Whether each of {@link #commandsOnTheSelection} is enabled, by its action command. */
    private static Map<String, Boolean> enabledStatesOfCommandsOnTheSelection() {
        return AppDriver.readOnEventThread(() -> {
            var states = new LinkedHashMap<String, Boolean>();

            commandsOnTheSelection().forEach(action -> states.put(AppDriver.commandOf(action), action.isEnabled()));

            return states;
        });
    }

    private static Stream<UIAction> commandsOnTheSelection() {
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
