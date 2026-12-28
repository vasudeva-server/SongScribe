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
import songscribe.e2e.SongFixture.Place;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.SaveAsAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The playback toolbar and what playback does to the rest of the application.
 * <p>
 * With Loop off, Play goes on to the end of the song and stops. With a note selected the Play button
 * starts at that note, and with Loop on the song then repeats from its beginning. After Rewind, Play
 * starts at the beginning. The song plays on when a preference changes. While the song's repeats are
 * unbalanced, Play with repeats disables the Play button, whose tooltip gives the reason; which rule
 * blocks playback is a declaration in {@link songscribe.lint.LintRule}. A command that the selection
 * refuses is still disabled after playback, and one that it accepts is enabled again. The selection
 * is the same after playback stops. While the song plays, a double-click on the title opens no
 * dialog, an arrow key moves no note, and Save and Save As are disabled. What the sequence holds for
 * a song is unit-tested in {@code songscribe.midi}.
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
        wasLoopSelected = AppDriver.readOnEventThread(PlaybackDriver.actions().loopPlayback()::isSelected);
        wasPlayWithRepeatsSelected =
            AppDriver.readOnEventThread(PlaybackDriver.actions().playWithRepeats()::isSelected);
        startTempo = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.PLAYBACK_TEMPO));
    }

    @AfterEach
    void stopAndRestoreThePreferences() {
        playback.stopPlayback();
        GuiActionRunner.execute(() -> {
            Prefs.put(PrefsKey.PLAYBACK_TEMPO, startTempo);
            PlaybackDriver.actions().loopPlayback().setSelected(wasLoopSelected);
            PlaybackDriver.actions().playWithRepeats().setSelected(wasPlayWithRepeatsSelected);
        });
    }

    @Test
    void testWithLoopOnPlayFromASingleSelectedNoteThenRepeatsTheSongFromItsBeginning() {
        // Its quarter notes last long enough to be read while they play.
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var first = SongFixture.REST_AND_QUARTER_NOTES.at(Place.FIRST_NOTE);
        var selected = SongFixture.REST_AND_QUARTER_NOTES.at(Place.THIRD_NOTE);
        score.selectNote(selected);
        playback.loopPlayback();

        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        playback.readWhilePlaying(score, selected, "the selected note", () -> true);
        playback.readWhilePlaying(score, first, "the first note of the song", () -> true);
    }

    @Test
    void testPlayWithANoteSelectedStopsAtTheEndOfTheSong() {
        // Its quarter notes last long enough to see that playback started.
        var fixture = SongFixture.REST_AND_QUARTER_NOTES;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(Place.FIRST_NOTE));

        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        playback.awaitPlaybackStart();
        playback.readWhilePlaying(score, fixture.at(Place.LAST_NOTE), "the last note", () -> true);
        playback.awaitPlaybackStop();
    }

    @Test
    void testPlayWithANoteSelectedStartsAtThatNote() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var selected = SongFixture.REST_AND_QUARTER_NOTES.at(Place.THIRD_NOTE);
        score.selectNote(selected);
        // The slowest tempo keeps the first note lit long enough to be the one that is read.
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.PERCENT_50));

        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        assertThat(playback.firstPlayingNoteIndex(score, selected.lineIndex()))
            .as("the index of the first note that plays")
            .isEqualTo(selected.elementIndex());
    }

    @Test
    void testRewindStopsTheSongAndTheNextPlayStartsAtItsBeginning() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var selected = SongFixture.REST_AND_QUARTER_NOTES.at(Place.THIRD_NOTE);
        score.selectNote(selected);
        // The slowest tempo keeps the first note lit long enough to be the one that is read.
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.PERCENT_50));
        app.clickToolbarButton(PlaybackDriver.actions().playStop());
        playback.awaitPlaybackStart();

        app.clickToolbarButton(PlaybackDriver.actions().rewind());
        playback.awaitPlaybackStop();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        // The rest before the first note may or may not be shown as playing.
        assertThat(playback.firstPlayingNoteIndex(score, selected.lineIndex()))
            .as("the index of the first note that plays after Rewind")
            .isLessThanOrEqualTo(SongFixture.REST_AND_QUARTER_NOTES.at(Place.FIRST_NOTE).elementIndex());
    }

    @Test
    void testTheInsertionPreviewHidesWhileTheSongPlaysAndComesBackWhenItStops() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        score.selectDuration(AppDriver.quarterNoteAction());
        app.robot().moveMouse(score.insertionPoint(ScoreDriver.FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        app.pause();
        assertThat(score.previewHover()).as("the preview before playback").isNotNull();
        playback.loopPlayback();

        // A shortcut, because a click on the Play button would take the mouse off the line.
        app.pressShortcut(PlaybackDriver.actions().playStop());
        playback.awaitPlaybackStart();
        assertThat(score.previewHover()).as("the preview during playback").isNull();

        app.pressShortcut(PlaybackDriver.actions().playStop());
        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
        assertThat(score.previewHover()).as("the preview after playback").isNotNull();
    }

    @Test
    void testADoubleClickOnTheTitleDuringPlaybackOpensNoDialog() {
        score.loadFixture(SongFixture.TITLE_AND_SUBTITLE);
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());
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

        app.clickToolbarButton(PlaybackDriver.actions().playStop());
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
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        score.deselectAll();
        // Without a loop the song can end during the steps in Preferences, on a slow machine or in
        // the slow mode of the suite.
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());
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
        var button = app.requireButtonOf(PlaybackDriver.actions().playStop());
        var playSign = AppDriver.readOnEventThread(button::getText);
        // Without a loop the song can end before the second click, which then starts it again.
        playback.loopPlayback();

        app.clickToolbarButton(PlaybackDriver.actions().playStop());
        var signWhilePlaying = AppDriver.readOnEventThread(button::getText);
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        assertThat(signWhilePlaying).as("the button shows another sign while the song plays").isNotEqualTo(playSign);
        assertThat(AppDriver.readOnEventThread(button::getText))
            .as("the button shows the play sign again after Stop").isEqualTo(playSign);
    }

    @Test
    void testTogglingPlayWithRepeatsOnASongWithUnbalancedRepeatsDisablesAndEnablesPlay() {
        var playWithRepeats = PlaybackDriver.actions().playWithRepeats();
        GuiActionRunner.execute(() -> playWithRepeats.setSelected(false));
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        var playToolTip = Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP);
        var blockedToolTip = Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("without repeats").isTrue();
        assertThat(playButtonToolTip()).as("the tooltip without repeats")
            .contains(playToolTip)
            .doesNotContain(blockedToolTip);

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("with repeats").isFalse();
        assertThat(playButtonToolTip()).as("the tooltip with repeats")
            .contains(blockedToolTip)
            .doesNotContain(playToolTip);

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("without repeats again").isTrue();
        assertThat(playButtonToolTip()).as("the tooltip without repeats again")
            .contains(playToolTip)
            .doesNotContain(blockedToolTip);
    }

    private String playButtonToolTip() {
        var button = app.requireButtonOf(PlaybackDriver.actions().playStop());

        return AppDriver.readOnEventThread(button::getToolTipText);
    }

    @Test
    void testAfterPlaybackACommandThatTheSelectionRefusesIsDisabledAndOneThatItAcceptsIsEnabled() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);

        // A run of quarter notes on different pitches takes no beam and no tie.
        score.selectRange(
            SongFixture.REST_AND_QUARTER_NOTES.at(Place.FIRST_NOTE),
            SongFixture.REST_AND_QUARTER_NOTES.at(Place.THIRD_NOTE));
        var onTheRun = enabledStatesOfCommandsOnTheSelection();
        assertThat(onTheRun)
            .containsEntry(AppDriver.commandOf(AppDriver.actions().flipStemDirectionAction), true)
            .containsEntry(AppDriver.commandOf(AppDriver.actions().toggleBeamAction), false)
            .containsEntry(AppDriver.commandOf(AppDriver.actions().toggleTieAction), false);
        assertThat(AppDriver.actions().tupletActions).as("the run takes some tuplet grades and not others")
            .anyMatch(app::isEnabled)
            .anyMatch(action -> !app.isEnabled(action));
        playAndStop();
        assertThat(enabledStatesOfCommandsOnTheSelection()).as("on the run, after playback").isEqualTo(onTheRun);
    }

    @Test
    void testTheSelectedRestIsStillSelectedAfterPlaybackStops() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var rest = SongFixture.REST_AND_QUARTER_NOTES.at(Place.REST);
        score.selectNote(rest);

        playAndStop();

        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getSingleSelectedElement()))
            .as("the rest is still selected")
            .isSameAs(GuiActionRunner.execute(() -> score.song().elementAt(rest)));
    }

    @Test
    void testTheModeButtonAndItsShortcutAreOffDuringPlayback() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            playback.awaitPlaybackStart();
            assertThat(score.isModeCycleButtonEnabled()).as("the mode button during playback").isFalse();
            assertThat(app.isEnabled(AppDriver.actions().cycleModeAction)).as("the mode shortcut during playback").isFalse();
        } finally {
            playback.stopPlayback();
        }

        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
        assertThat(score.isModeCycleButtonEnabled()).as("the mode button after playback").isTrue();
        assertThat(app.isEnabled(AppDriver.actions().cycleModeAction)).as("the mode shortcut after playback").isTrue();
    }

    @Test
    void testAnArrowKeyMovesNoNoteDuringPlayback() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var note = SongFixture.REST_AND_QUARTER_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(note);
        var start = score.staffPositionOf(note);
        playback.loopPlayback();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            playback.awaitPlaybackStart();
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0));

            assertThat(score.staffPositionOf(note)).as("the note does not move").isEqualTo(start);
        } finally {
            playback.stopPlayback();
        }

        assertThat(new UndoDriver(app).canUndo()).as("there is no undo step").isFalse();
    }

    @Test
    void testSaveAndSaveAsAreDisabledWhileASongThatHasAFilePlays(@TempDir Path directory) {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES, directory.resolve("played.musicxml").toFile());

        try {
            assertThat(isFileMenuItemEnabled(SaveAction.class)).as("Save before playback").isTrue();
            playback.loopPlayback();
            app.clickToolbarButton(PlaybackDriver.actions().playStop());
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
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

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
                AppDriver.actions().toggleBeamAction,
                AppDriver.actions().toggleTieAction,
                AppDriver.actions().flipStemDirectionAction,
                AppDriver.actions().autoStemDirectionAction,
                AppDriver.tempoChangeAction(),
                AppDriver.beatChangeAction()),
            AppDriver.actions().tupletActions.stream());
    }
}
