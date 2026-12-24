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

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.e2e.SongFixture.Place;
import songscribe.midi.PlayingNoteMarker;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Play button starts the song at the selection, and a preference changed while the song plays
 * applies to it. What the sequence holds for a song is unit-tested in {@code songscribe.midi}.
 */
class PlaybackTest extends E2ETest {

    private final PlaybackDriver playback = new PlaybackDriver();
    private final DialogDriver dialogs = new DialogDriver(app);

    @AfterEach
    void stopAndRestoreTheTempo() {
        playback.stopPlayback();
        GuiActionRunner.execute(() -> Prefs.reset(PrefsKey.PLAYBACK_TEMPO));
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
        assertThat(playback.firstMarker())
            .as("the first element that plays")
            .isEqualTo(new PlayingNoteMarker(second.lineIndex(), second.elementIndex()));
    }

    @Test
    void testATempoChosenInThePreferencesAppliesToTheSongThatPlays() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);
        score.deselectAll();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);
        playback.awaitPlaybackStart();
        var tempoBefore = playback.firstTempo();

        var dialog = dialogs.awaitDialog(() -> Actions.PREFERENCES_ACTION.open(), PreferencesDialog.class);

        try {
            dialogs.selectTab(dialog, Strings.LABEL_PREFS_TAB_PLAY);
            var slider = dialog.slider(PreferencesDialog.TEMPO_SLIDER);
            slider.slideTo(AppDriver.readOnEventThread(slider.target()::getMinimum));
            app.robot().waitForIdle();

            assertThat(playback.isPlaying()).as("the song plays on").isTrue();
            assertThat(playback.firstTempo()).as("the tempo of the song that plays").isNotEqualTo(tempoBefore);
        } finally {
            app.robot().close(dialog.target());
            app.robot().waitForIdle();
        }
    }
}
