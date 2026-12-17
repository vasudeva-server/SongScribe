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

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.TupletGrade;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The check mark of the Trill and the Triplet menu items follows Undo and Redo of the command on a
 * selection that stays where it is. One row is the trill and one the triplet, because each action
 * refreshes its own check mark.
 */
class CheckMarkAfterUndoTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    /**
     * One checkable command.
     *
     * @param description names the parameterized case
     * @param action      answers the action, which exists only once the frame is built
     */
    private record ToggleCase(String description, Supplier<UIAction> action) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ToggleCase> toggleCases() {
        return Stream.of(
            new ToggleCase("trill", () -> Actions.TRILL_ACTION),
            new ToggleCase("triplet", CheckMarkAfterUndoTest::tripletAction)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection(ToggleCase testCase) {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectNote(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        app.shiftClickAt(score.elementScreenPoint(SongFixture.THREE_NOTES.at(Place.THIRD_NOTE)));
        var action = testCase.action().get();
        assertThat(app.isEnabled(action)).as("the three notes take the command").isTrue();
        assertThat(app.isMenuItemChecked(action)).as("before the command").isFalse();

        app.clickMenuItem(action);
        assertThat(app.isMenuItemChecked(action)).as("after the command").isTrue();

        undo.undo();
        assertThat(app.isMenuItemChecked(action)).as("after Undo").isFalse();

        undo.redo();
        assertThat(app.isMenuItemChecked(action)).as("after Redo").isTrue();
    }

    private static UIAction tripletAction() {
        return Actions.TOGGLE_TUPLET_ACTIONS.stream()
            .filter(action -> action.getGrade() == TupletGrade.TRIPLET)
            .findFirst()
            .orElseThrow();
    }
}
