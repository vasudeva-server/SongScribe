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
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Mode;
import songscribe.ui.action.ModeAction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * The keys of the score's two modes: the shortcut that switches between edit mode and select
 * mode, and Escape in select mode.
 */
class ScoreModeKeysTest extends E2ETest {

    private static final KeyStroke ESCAPE = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);

    @Test
    void testTheModeShortcutSwitchesToTheOtherModeAndChecksItsAction() {
        score.newSong();
        assertThat(mode()).as("a new song starts in edit mode").isEqualTo(Mode.EDIT);

        app.pressShortcut(AppDriver.actions().cycleModeAction);

        assertThat(mode()).as("the shortcut switches to select mode").isEqualTo(Mode.SELECT);
        assertThat(isChecked(AppDriver.actions().modeActions.of(Mode.SELECT))).as("select mode is checked").isTrue();
        assertThat(isChecked(AppDriver.actions().modeActions.of(Mode.EDIT))).as("edit mode is not checked").isFalse();

        app.pressShortcut(AppDriver.actions().cycleModeAction);

        assertThat(mode()).as("the shortcut switches back to edit mode").isEqualTo(Mode.EDIT);
        assertThat(isChecked(AppDriver.actions().modeActions.of(Mode.EDIT))).as("edit mode is checked").isTrue();
        assertThat(isChecked(AppDriver.actions().modeActions.of(Mode.SELECT))).as("select mode is not checked").isFalse();
    }

    @Test
    void testAClickOnTheStaffHeaderSwitchesToSelectModeAndTheModeButtonShowsIt() {
        score.newSong();

        app.clickAt(score.staffHeaderPoint(ScoreDriver.FIRST_LINE));

        assertThat(mode()).as("the click switches to select mode").isEqualTo(Mode.SELECT);
        // The mode cycle button takes the action command of the current mode as its name.
        assertThatCode(() -> app.requireButtonOf(AppDriver.actions().modeActions.of(Mode.SELECT)))
            .as("the mode button shows select mode")
            .doesNotThrowAnyException();
    }

    @Test
    void testEscapeInSelectModeClearsTheSelection() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.THIRD_NOTE));
        assertThat(score.selection()).as("the notes are selected").isNotNull();

        app.pressKey(ESCAPE);

        assertThat(score.selection()).as("Escape clears the selection").isNull();
        assertThat(mode()).as("Escape leaves select mode on").isEqualTo(Mode.SELECT);
    }

    private Mode mode() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getMode());
    }

    private static boolean isChecked(ModeAction action) {
        return AppDriver.readOnEventThread(action::isSelected);
    }
}
