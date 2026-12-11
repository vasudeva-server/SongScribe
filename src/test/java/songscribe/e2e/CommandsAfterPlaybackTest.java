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
import java.util.Objects;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A command that the score refuses on the current selection stays disabled when playback ends.
 * Playback disables every command here, so its end recomputes them all.
 */
class CommandsAfterPlaybackTest extends AttachmentDialogE2ETest {

    private static final int FIRST_REST = 0;

    /** The first and the last note of the selected run. */
    private static final int RUN_START = 1;
    private static final int RUN_END = 3;

    /** No two neighbors on one pitch, so none can be tied, and enough notes to play for some seconds. */
    private static final int[] STAFF_POSITIONS = { 0, 1, 2, 0, 1, 2, 0 };

    private static final int PLAYBACK_TIMEOUT_MS = 10_000;

    /** Playback returns without playing while MIDI is closed. */
    @BeforeAll
    void openMidiForPlayback() throws InterruptedException {
        openMidi();
    }

    @Test
    void testEachCommandHasTheSameStateAfterPlaybackAsBefore() {
        resetSong();
        insertQuarterRestAt(insertionPoint(LINE, MIDDLE_STAFF_LINE));
        // Not quarter notes: a click on the duration that the rest left chosen turns it off.
        buildNotes(Actions.HALF_NOTE_ACTION, STAFF_POSITIONS);

        // A run of half notes on different pitches takes no beam and no tie.
        selectNote(LINE, RUN_START);
        shiftClickAt(noteScreenPosition(LINE, RUN_END));
        var onTheRun = enabledStates();
        assertThat(onTheRun)
            .containsEntry(Actions.FLIP_STEM_DIRECTION_ACTION.getActionCommand(), true)
            .containsEntry(Actions.TOGGLE_BEAM_ACTION.getActionCommand(), false)
            .containsEntry(Actions.TOGGLE_TIE_ACTION.getActionCommand(), false);
        assertThat(Actions.TOGGLE_TUPLET_ACTIONS).as("the run takes some tuplet grades and not others")
            .anyMatch(E2ETest::isEnabled)
            .anyMatch(action -> !isEnabled(action));
        playAndStop();
        assertThat(enabledStates()).as("on the run, after playback").isEqualTo(onTheRun);

        // A rest has no stem, and the song's first element takes no tempo change or beat change.
        selectNote(LINE, FIRST_REST);
        var onTheRest = enabledStates();
        assertThat(onTheRest)
            .containsEntry(Actions.FLIP_STEM_DIRECTION_ACTION.getActionCommand(), false)
            .containsEntry(Actions.TEMPO_CHANGE_ACTION.getActionCommand(), false)
            .containsEntry(Actions.BEAT_CHANGE_ACTION.getActionCommand(), false);
        playAndStop();
        assertThat(GuiActionRunner.execute(() -> scoreView().getSingleSelectedElement()))
            .as("the rest is still selected")
            .isSameAs(GuiActionRunner.execute(() -> song().getLine(LINE).getElement(FIRST_REST)));
        assertThat(enabledStates()).as("on the rest, after playback").isEqualTo(onTheRest);
    }

    private void playAndStop() {
        clickAction(PlaybackController.PLAY_STOP_ACTION);

        try {
            awaitPlaying(true);
            assertThat(enabledStates()).as("playback disables every command").doesNotContainValue(true);
        } finally {
            stopPlayback();
        }

        awaitPlaying(false);
        robot.waitForIdle();
    }

    private static void awaitPlaying(boolean playing) {
        Pause.pause(new Condition(playing ? "playback starts" : "playback stops") {
            @Override
            public boolean test() {
                return isPlaying() == playing;
            }
        }, Timeout.timeout(PLAYBACK_TIMEOUT_MS));
    }

    /** Whether each command is enabled, by its action command. */
    private static Map<String, Boolean> enabledStates() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var states = new LinkedHashMap<String, Boolean>();

            commands().forEach(action -> states.put(action.getActionCommand(), action.isEnabled()));

            return states;
        }));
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
