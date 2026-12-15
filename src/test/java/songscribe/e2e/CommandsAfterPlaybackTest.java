/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.e2e;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A command that the score refuses on the current selection stays disabled when playback ends.
 * Playback disables every command here, so its end recomputes them all.
 */
class CommandsAfterPlaybackTest extends E2ETest {

    private final PlaybackDriver playback = new PlaybackDriver();

    @Test
    void testEachCommandHasTheSameStateOnTheRunOfNotesAfterPlaybackAsBefore() {
        score.loadFixture(SongFixture.REST_AND_HALF_NOTES);

        // A run of half notes on different pitches takes no beam and no tie.
        score.selectNote(SongFixture.REST_AND_HALF_NOTES.at(Place.FIRST_NOTE));
        app.shiftClickAt(score.elementScreenPoint(SongFixture.REST_AND_HALF_NOTES.at(Place.THIRD_NOTE)));
        var onTheRun = enabledStates();
        assertThat(onTheRun)
            .containsEntry(Actions.FLIP_STEM_DIRECTION_ACTION.getActionCommand(), true)
            .containsEntry(Actions.TOGGLE_BEAM_ACTION.getActionCommand(), false)
            .containsEntry(Actions.TOGGLE_TIE_ACTION.getActionCommand(), false);
        assertThat(Actions.TOGGLE_TUPLET_ACTIONS).as("the run takes some tuplet grades and not others")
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
            .containsEntry(Actions.FLIP_STEM_DIRECTION_ACTION.getActionCommand(), false)
            .containsEntry(Actions.TEMPO_CHANGE_ACTION.getActionCommand(), false)
            .containsEntry(Actions.BEAT_CHANGE_ACTION.getActionCommand(), false);
        playAndStop();
        assertThat(GuiActionRunner.execute(() -> score.scoreView().getSingleSelectedElement()))
            .as("the rest is still selected")
            .isSameAs(GuiActionRunner.execute(() -> score.song().elementAt(rest)));
        assertThat(enabledStates()).as("on the rest, after playback").isEqualTo(onTheRest);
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

            commands().forEach(action -> states.put(action.getActionCommand(), action.isEnabled()));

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
            Actions.TOGGLE_TUPLET_ACTIONS.stream());
    }
}
