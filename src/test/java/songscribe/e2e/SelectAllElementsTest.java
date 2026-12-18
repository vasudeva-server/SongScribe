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

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/** Select All selects every selectable element of the line that holds the selection. */
class SelectAllElementsTest extends E2ETest {

    @Test
    void testSelectAllSelectsEveryElementOfTheActiveLine() {
        var fixture = SongFixture.TWO_LINES_OF_TWO_NOTES;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(Place.FIRST_NOTE));
        assertThat(app.isEnabled(Actions.SELECT_ALL_ELEMENTS_ACTION)).as("a selected note enables it").isTrue();

        app.clickMenuItem(Actions.SELECT_ALL_ELEMENTS_ACTION);

        var selection = AppDriver.readOnEventThread(() -> score.scoreView().getSelection());
        var line = AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE));
        var selectableCount = AppDriver.readOnEventThread(line::effectiveElementCount);
        assertThat(selection).as("the command leaves a selection").isNotNull();
        assertThat(selection.line()).as("on the active line").isSameAs(line);
        assertThat(selection.range().begin()).as("from the first element").isZero();
        assertThat(selection.range().end()).as("to the last selectable element").isEqualTo(selectableCount - 1);
    }
}
