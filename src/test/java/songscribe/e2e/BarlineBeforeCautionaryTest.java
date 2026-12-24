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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/**
 * A click with a double barline on the single barline that a cautionary key signature draws replaces
 * it, and a click with a single barline on that double barline changes it back. A note goes in front of
 * the barline, also when the click is behind it.
 */
class BarlineBeforeCautionaryTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);
        score.enterEditMode();
        var typesBefore = elementTypes();
        var barline = new ElementLocation(FIRST_LINE, typesBefore.size());

        score.selectBarline(ElementType.DOUBLE_BARLINE);
        app.clickAt(score.cautionaryBarlinePoint(FIRST_LINE));
        assertThat(elementTypes())
            .as("the line ends in the double barline")
            .hasSize(typesBefore.size() + 1)
            .endsWith(ElementType.DOUBLE_BARLINE);

        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.elementScreenPoint(barline));
        assertThat(elementTypes())
            .as("the single barline takes the place of the double one")
            .hasSize(typesBefore.size() + 1)
            .endsWith(ElementType.SINGLE_BARLINE);

        undo.undo();
        undo.undo();
        assertThat(elementTypes()).as("two Undos restore the line").isEqualTo(typesBefore);
    }

    @Test
    void testAClickPastTheBarlineBeforeACautionaryPlacesANoteInFrontOfTheBarline() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);
        score.enterEditMode();
        score.selectBarline(ElementType.DOUBLE_BARLINE);
        app.clickAt(score.cautionaryBarlinePoint(FIRST_LINE));
        var expected = new ArrayList<>(elementTypes());
        expected.add(expected.size() - 1, ElementType.CROTCHET);

        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        app.clickAt(score.cautionaryPoint(FIRST_LINE));

        assertThat(elementTypes()).as("the double barline still ends the line").isEqualTo(expected);
    }

    private List<ElementType> elementTypes() {
        return AppDriver.readOnEventThread(
            () -> score.song().getLine(FIRST_LINE).getElements().stream().map(element -> element.getType()).toList());
    }
}
