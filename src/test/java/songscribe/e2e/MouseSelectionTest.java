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

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A press with Shift down on an element of the line that holds the selected range keeps the
 * selection. Every other press replaces it.
 */
class MouseSelectionTest extends E2ETest {

    @Test
    void testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        score.selectRange(firstNote, fixture.at(Place.SECOND_NOTE));

        app.clickAt(score.elementScreenPoint(firstNote));

        assertSelected("only the clicked note is selected", ElementRange.single(firstNote.elementIndex()));
    }

    @Test
    void testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        var secondNote = fixture.at(Place.SECOND_NOTE);
        var thirdNote = fixture.at(Place.THIRD_NOTE);
        score.selectRange(firstNote, secondNote);
        assertSelected("the Shift-click extends the selection",
            new ElementRange(firstNote.elementIndex(), secondNote.elementIndex()));

        app.clickWithShiftAfterPressAt(score.elementScreenPoint(thirdNote));

        assertSelected("only the third note is selected", ElementRange.single(thirdNote.elementIndex()));
    }

    private void assertSelected(String description, ElementRange expected) {
        var selection = score.selection();
        assertThat(selection).as(description).isNotNull();
        assertThat(selection.range()).as(description).isEqualTo(expected);
    }
}
