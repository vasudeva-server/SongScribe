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

import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The toolbar actions follow the selection: each is enabled for the elements that are selected now,
 * and the duration that the user chose comes back when a selection goes.
 */
class SelectionActionStatesTest extends E2ETest {

    @Test
    void testAnAccidentalIsEnabledForANoteSelectedAfterARest() {
        var fixture = SongFixture.REST_AND_HALF_NOTES;
        score.loadFixture(fixture);

        score.selectNote(fixture.at(SongFixture.Place.REST));
        assertThat(app.isEnabled(Actions.SHARP_ACTION)).as("the sharp is enabled for the rest").isFalse();

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        assertThat(app.isEnabled(Actions.SHARP_ACTION)).as("the sharp is enabled for the note").isTrue();
    }

    @Test
    void testTheChosenDurationComesBackWhenASelectedEmptyLineIsDeselected() {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);
        score.selectDuration(Actions.EIGHTH_NOTE_ACTION);

        score.selectLine(ScoreDriver.FIRST_LINE);
        assertThat(isEighthNoteChosen()).as("no duration is chosen while the line is selected").isFalse();

        score.deselectAll();
        assertThat(isEighthNoteChosen()).as("the eighth note is chosen again").isTrue();
    }

    private static boolean isEighthNoteChosen() {
        return AppDriver.readOnEventThread(Actions.EIGHTH_NOTE_ACTION::isSelected);
    }
}
