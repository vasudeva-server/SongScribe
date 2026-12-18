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

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/** Toggle Tie ties the selected notes, and one Undo takes the tie away. */
class TieToggleTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testToggleTieOnTwoNotesOfOnePitchTiesThemAndOneUndoRemovesTheTie() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var anchor = fixture.at(Place.FIRST_NOTE);
        score.selectNote(anchor);
        app.shiftClickAt(score.elementScreenPoint(fixture.at(Place.SECOND_NOTE)));
        var action = Actions.TOGGLE_TIE_ACTION;
        assertThat(app.isEnabled(action)).as("two notes on one pitch take a tie").isTrue();
        assertThat(isTiedToNext(anchor)).as("before the command").isFalse();

        app.clickToolbarButton(action);

        assertThat(isTiedToNext(anchor)).as("the command ties the two notes").isTrue();

        undo.undo();

        assertThat(isTiedToNext(anchor)).as("one Undo removes the tie").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    private boolean isTiedToNext(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> score.song().elementAt(location) instanceof NoteElement note && note.isTiedToNext());
    }
}
