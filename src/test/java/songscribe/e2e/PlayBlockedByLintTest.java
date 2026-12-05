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

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * While the song's repeats are unbalanced, Play with repeats is disabled and the Play button's
 * tooltip gives the reason. Which rule blocks playback is a declaration in
 * {@link songscribe.lint.LintRule}.
 */
class PlayBlockedByLintTest extends MessagesPanelE2ETest {

    @AfterAll
    void resetPlayWithRepeats() {
        GuiActionRunner.execute(() -> Prefs.reset(PrefsKey.PLAY_WITH_REPEATS));
    }

    @Test
    void testUnbalancedRepeatsDisablePlayAndItsTooltipGivesTheReason() {
        // Unbalanced repeats block only a playback that plays the repeats. The toolbar's toggle
        // is disabled without MIDI, as in the test JVM, so the preference is set as the toggle's
        // command sets it.
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAY_WITH_REPEATS, true));

        var playText = Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP);
        var blockedText = Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP);

        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        assertThat(playButtonToolTip()).as("with balanced repeats").contains(playText).doesNotContain(blockedText);

        buildANoteAnOpenRepeatAndARest();

        assertThat(GuiActionRunner.execute(PlaybackController.PLAY_STOP_ACTION::isEnabled))
            .as("unbalanced repeats disable Play").isFalse();
        assertThat(playButtonToolTip()).as("with unbalanced repeats").contains(blockedText).doesNotContain(playText);
    }

    private String playButtonToolTip() {
        var button = findButtonByName(PlaybackController.PLAY_STOP_ACTION.getActionCommand());

        return String.valueOf(GuiActionRunner.execute(() -> {
            return button.getToolTipText();
        }));
    }
}
