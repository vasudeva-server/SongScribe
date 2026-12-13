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
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * While the song's repeats are unbalanced, Play with repeats is disabled and the Play button's
 * tooltip gives the reason. Which rule blocks playback is a declaration in
 * {@link songscribe.lint.LintRule}.
 */
class PlayBlockedByLintTest extends E2ETest {

    /** A note with no lyric, a left repeat with no right repeat, and a rest. */
    private static final String OPEN_REPEAT_FIXTURE = "note-open-repeat-rest";

    @AfterEach
    void resetPlayWithRepeats() {
        GuiActionRunner.execute(() -> Prefs.reset(PrefsKey.PLAY_WITH_REPEATS));
    }

    @Test
    void testBalancedRepeatsGiveThePlayTooltip() {
        playWithRepeats();
        score.loadFixture(ScoreDriver.THREE_NOTES);

        assertThat(playButtonToolTip()).as("with balanced repeats")
            .contains(Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP))
            .doesNotContain(Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP));
    }

    @Test
    void testUnbalancedRepeatsDisablePlayAndItsTooltipGivesTheReason() {
        playWithRepeats();
        score.loadFixture(OPEN_REPEAT_FIXTURE);

        assertThat(GuiActionRunner.execute(PlaybackController.PLAY_STOP_ACTION::isEnabled))
            .as("unbalanced repeats disable Play").isFalse();
        assertThat(playButtonToolTip()).as("with unbalanced repeats")
            .contains(Strings.get(Strings.ACTION_PLAY_BLOCKED_TOOLTIP))
            .doesNotContain(Strings.get(Strings.ACTION_PLAY_PLAY_TOOLTIP));
    }

    /**
     * Unbalanced repeats block only a playback that plays the repeats. The toolbar's toggle is
     * disabled without MIDI, as in the test JVM, so the preference is set as the toggle's command
     * sets it.
     */
    private static void playWithRepeats() {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.PLAY_WITH_REPEATS, true));
    }

    private String playButtonToolTip() {
        var button = app.findButtonByName(PlaybackController.PLAY_STOP_ACTION.getActionCommand());

        return String.valueOf(GuiActionRunner.execute(() -> {
            return button.getToolTipText();
        }));
    }
}
