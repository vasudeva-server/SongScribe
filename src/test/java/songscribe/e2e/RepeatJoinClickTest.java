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

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.ToggleNotationAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A click with a repeat that then stands directly beside its opposite leaves one sign, whether the
 * click is on an element or in a space. Which signs join is unit-tested.
 */
class RepeatJoinClickTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote() {
        score.loadFixture(SongFixture.NOTE_BETWEEN_REPEATS);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(FIRST_LINE);

        score.selectRepeat(ElementType.REPEAT_LEFT);
        app.clickAt(score.elementScreenPoint(SongFixture.NOTE_BETWEEN_REPEATS.at(Place.FIRST_NOTE_AFTER_REPEAT)));

        assertThat(types()).as("the note is gone and the two repeats are one").containsExactly(
            ElementType.CROTCHET, ElementType.REPEAT_LEFT_RIGHT, ElementType.REPEAT_LEFT, ElementType.CROTCHET);

        undo.undo();

        undo.assertUnmodified(cleanTitle, "one Undo takes the click back");
        assertThat(score.elementsOf(FIRST_LINE)).as("Undo restores the note and the repeat").isEqualTo(elementsBefore);
    }

    @Test
    void testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas() {
        score.loadFixture(SongFixture.NOTE_BETWEEN_REPEATS);

        score.selectRepeat(ElementType.REPEAT_LEFT);
        app.clickAt(score.insertionPointAfter(
            SongFixture.NOTE_BETWEEN_REPEATS.at(Place.REPEAT), ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(types()).as("the two repeats are one").containsExactly(
            ElementType.CROTCHET, ElementType.REPEAT_LEFT_RIGHT, ElementType.CROTCHET, ElementType.REPEAT_LEFT,
            ElementType.CROTCHET);
        var undoLabel = undo.undoLabel();

        app.pressKey(ToggleNotationAction.FALL_KEYSTROKE);

        assertThat(hasAnySlide()).as("no note has a fall").isFalse();
        assertThat(undo.undoLabel()).as("the key adds no undo step").isEqualTo(undoLabel);
    }

    /** The types on the line, without the final barline that the song maintains. */
    private List<ElementType> types() {
        return score.elementsOf(FIRST_LINE).stream()
            .limit(score.elementCount(FIRST_LINE))
            .map(StaffElement::getType)
            .toList();
    }

    private boolean hasAnySlide() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).getElements().stream()
            .anyMatch(element -> element instanceof NoteElement note && note.getSlide() != null));
    }
}
