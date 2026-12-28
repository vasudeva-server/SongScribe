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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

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
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The playback toolbar and what playback does to the rest of the application.
 * <p>
 * With a note selected the Play button starts at that note, and with Loop on the song then repeats
 * from its beginning. After Rewind, Play starts at the beginning. The song plays on when a preference
 * changes. While the song's repeats are unbalanced, Play with repeats disables the Play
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
        // Its half notes last long enough to be read while they play.
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var first = SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE);
        var selected = SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE);
        score.selectNote(selected);
        playback.loopPlayback();

        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        playback.readWhilePlaying(score, selected, "the selected note", () -> true);
        playback.readWhilePlaying(score, first, "the first note of the song", () -> true);
    }

    @Test
    void testPlayWithANoteSelectedStartsAtThatNote() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var selected = SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE);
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
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        var selected = SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE);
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
            .isLessThanOrEqualTo(SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE).elementIndex());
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
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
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

    private record RepeatsCase(
        String description,
        SongFixture fixture,
        boolean isPlayEnabled,
        String shownToolTip,
        String absentToolTip
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<RepeatsCase> repeatsCases() {
        var playToolTip = Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP);
        var blockedToolTip = Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP);

        return Stream.of(
            new RepeatsCase("balanced repeats", SongFixture.THREE_NOTES, true, playToolTip, blockedToolTip),
            new RepeatsCase("unbalanced repeats", SongFixture.NOTE_OPEN_REPEAT_REST, false, blockedToolTip, playToolTip));
    }

    @ParameterizedTest
    @MethodSource("repeatsCases")
    void testWithRepeatsOnPlayIsEnabledOnlyForBalancedRepeatsAndItsTooltipSaysWhy(RepeatsCase repeatsCase) {
        playWithRepeats();
        score.loadFixture(repeatsCase.fixture());

        assertThat(app.isEnabled(PlaybackDriver.actions().playStop()))
            .as("whether Play is enabled").isEqualTo(repeatsCase.isPlayEnabled());
        assertThat(playButtonToolTip()).as("the tooltip of Play")
            .contains(repeatsCase.shownToolTip())
            .doesNotContain(repeatsCase.absentToolTip());
    }

    @Test
    void testTogglingPlayWithRepeatsOnASongWithUnbalancedRepeatsDisablesAndEnablesPlay() {
        var playWithRepeats = PlaybackDriver.actions().playWithRepeats();
        GuiActionRunner.execute(() -> playWithRepeats.setSelected(false));
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("without repeats").isTrue();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("with repeats").isFalse();

        app.clickToolbarButton(playWithRepeats);
        assertThat(app.isEnabled(PlaybackDriver.actions().playStop())).as("without repeats again").isTrue();
    }

    /** Unbalanced repeats block only a playback that plays the repeats. */
    private static void playWithRepeats() {
        GuiActionRunner.execute(() -> PlaybackDriver.actions().playWithRepeats().setSelected(true));
    }

    private String playButtonToolTip() {
        var button = app.requireButtonOf(PlaybackDriver.actions().playStop());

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
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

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
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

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
                Actions.TOGGLE_BEAM_ACTION,
                Actions.TOGGLE_TIE_ACTION,
                Actions.FLIP_STEM_DIRECTION_ACTION,
                Actions.AUTO_STEM_DIRECTION_ACTION,
                Actions.TEMPO_CHANGE_ACTION,
                Actions.BEAT_CHANGE_ACTION),
            Actions.TUPLET_ACTIONS.stream());
    }
}
