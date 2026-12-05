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

import java.awt.Point;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.dom.BarElement;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The edits that move a key and leave a mid-line key change restating the key already in effect:
 * deleting a line, pasting a key change, and each commit of the Key Change dialog. Each removes the
 * stranded key change with the barline in front of it, and one Undo restores what the edit
 * removed. Which key changes a move strands is unit-tested in {@code KeyChangeStrandingTest}.
 */
class KeyMoveStrandsKeyChangeTest extends KeyChangeE2ETest {

    /** The two notes of a copied run that also holds a barline and a key change. */
    private static final int NOTES_IN_COPIED_RUN = 2;

    @Test
    void testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth() {
        loadFixture(FIXTURE);

        var lineCount = lineCount();
        var secondLine = elementsOf(SECOND_LINE);
        var thirdLine = elementsOf(THIRD_LINE);

        enterSelectMode();
        clickAt(staffHeaderPoint(SECOND_LINE));
        clickAction(Actions.DELETE_ACTION);

        assertThat(lineCount()).as("the selected line is deleted").isEqualTo(lineCount - 1);
        assertThat(runningKeyOf(SECOND_LINE))
            .as("the line after the deleted one takes the key of the line before it")
            .isEqualTo(Key.NO_ACCIDENTALS);
        assertThat(elementsOf(SECOND_LINE))
            .as("its key change to C, now restating the key in effect, goes with its barline")
            .hasSize(thirdLine.size() - STRANDED_ELEMENT_COUNT)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .noneMatch(element -> element.equals(BarElement.class.getSimpleName()));

        clickAction(Actions.UNDO_ACTION);

        assertThat(lineCount()).as("one Undo restores the deleted line").isEqualTo(lineCount);
        assertThat(elementsOf(SECOND_LINE)).as("the deleted line returns as it was").isEqualTo(secondLine);
        assertThat(elementsOf(THIRD_LINE))
            .as("the removed key change and its barline return on the same Undo")
            .isEqualTo(thirdLine);
        assertThat(runningKeyOf(THIRD_LINE)).as("the line after it inherits D♭ again").isEqualTo(Key.FIVE_FLATS);
    }

    @Test
    void testAPastedKeyChangeLandsOnlyWhereItChangesTheKeyAndRemovesTheOneItStrands() {
        loadFixture(FIXTURE);

        var secondLineSize = elementsOf(SECOND_LINE).size();

        copyRun(SECOND_LINE, SECOND_NOTE, NOTE_AFTER_KEY_CHANGE);
        pasteAt(insertionPoint(SECOND_LINE, MIDDLE_STAFF_LINE));

        assertThat(elementsOf(SECOND_LINE))
            .as("a key change to D♭ pasted where D♭ is already running is dropped with its barline")
            .hasSize(secondLineSize + NOTES_IN_COPIED_RUN)
            .filteredOn(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .hasSize(1);

        copyRun(THIRD_LINE, SECOND_NOTE, NOTE_AFTER_KEY_CHANGE);
        pasteAt(insertionPointBefore(THIRD_LINE, SECOND_NOTE, MIDDLE_STAFF_LINE));

        var thirdLine = elementsOf(THIRD_LINE);
        var keyChanges = thirdLine.stream()
            .filter(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .toList();
        assertThat(keyChanges)
            .as("the pasted key change to C lands, and the original one it strands goes")
            .containsExactly(describeKeyChange(Key.NO_ACCIDENTALS));
        assertThat(thirdLine.get(thirdLine.indexOf(keyChanges.getFirst()) - 1))
            .as("the pasted key change lands with its barline")
            .isEqualTo(BarElement.class.getSimpleName());
        assertThat(thirdLine)
            .as("the original key change's barline goes with it")
            .filteredOn(element -> element.equals(BarElement.class.getSimpleName()))
            .hasSize(1);
    }

    @Test
    void testALineKeyThatStrandsItsKeyChangeRemovesItAndOneUndoRestoresIt() {
        loadFixture(FIXTURE);

        var secondLine = elementsOf(SECOND_LINE);
        var lineKey = ownKeyOf(SECOND_LINE);
        var strandedKey = keyAt(SECOND_LINE, MID_LINE_KEY_CHANGE);

        var dialog = openOnHeader(SECOND_LINE);
        choose(dialog, strandedKey);
        pressOk(dialog);

        var stranded = secondLine.size() - STRANDED_ELEMENT_COUNT;
        assertThat(elementsOf(SECOND_LINE))
            .as("the key change that restates the new line key goes with its barline")
            .hasSize(stranded)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .noneMatch(element -> element.equals(BarElement.class.getSimpleName()));
        assertThat(ownKeyOf(SECOND_LINE)).as("the line takes the chosen key").isEqualTo(strandedKey);
        assertThat(runningKeyOf(THIRD_LINE)).as("the next line still inherits it").isEqualTo(strandedKey);

        undo();
        assertThat(elementsOf(SECOND_LINE)).as("one Undo restores the key change and its barline").isEqualTo(secondLine);
        assertThat(ownKeyOf(SECOND_LINE)).as("and the line key").isEqualTo(lineKey);
        assertThat(canUndo()).as("the edit was one undo step").isFalse();

        redo();
        assertThat(elementsOf(SECOND_LINE)).as("Redo removes them again").hasSize(stranded);
        assertThat(ownKeyOf(SECOND_LINE)).as("Redo sets the line key again").isEqualTo(strandedKey);
    }

    @Test
    void testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollows() {
        loadFixture(FIXTURE);

        var secondLine = elementsOf(SECOND_LINE);
        var keyInFront = Objects.requireNonNull(ownKeyOf(SECOND_LINE));

        var dialog = openOnKeyChange(SECOND_LINE, MID_LINE_KEY_CHANGE);
        choose(dialog, keyInFront);
        pressOk(dialog);

        assertThat(elementsOf(SECOND_LINE))
            .as("the key change is removed with its barline rather than rewritten")
            .hasSize(secondLine.size() - STRANDED_ELEMENT_COUNT)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()));
        assertThat(runningKeyOf(THIRD_LINE)).as("the next line inherits the key in front").isEqualTo(keyInFront);
    }

    @Test
    void testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLine() {
        loadFixture(FIXTURE);

        var secondLineSize = elementsOf(SECOND_LINE).size();
        var laterKey = keyAt(SECOND_LINE, MID_LINE_KEY_CHANGE);

        var dialog = openAtNewPosition(SECOND_LINE, SECOND_NOTE);
        choose(dialog, laterKey);
        pressOk(dialog);

        var secondLine = elementsOf(SECOND_LINE);
        var keyChanges = secondLine.stream()
            .filter(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .toList();
        assertThat(keyChanges)
            .as("exactly one key change to that key stays on the line")
            .containsExactly(describeKeyChange(laterKey));
        assertThat(secondLine.get(secondLine.indexOf(keyChanges.getFirst()) - 1))
            .as("the new key change lands with a barline of its own")
            .isEqualTo(BarElement.class.getSimpleName());
        assertThat(secondLine.indexOf(keyChanges.getFirst()))
            .as("the key change that stays is the new one, behind the barline placed before the second note")
            .isEqualTo(SECOND_NOTE + 1);
        assertThat(secondLine)
            .as("the stranded key change goes with its barline")
            .hasSize(secondLineSize)
            .filteredOn(element -> element.equals(BarElement.class.getSimpleName()))
            .hasSize(1);
    }

    /** Selects the run from one note to another on a line and copies it. */
    private void copyRun(int lineIndex, int firstElementIndex, int lastElementIndex) {
        enterSelectMode();
        clickAt(noteScreenPosition(lineIndex, firstElementIndex));
        shiftClickAt(noteScreenPosition(lineIndex, lastElementIndex));
        clickAction(Actions.COPY_ACTION);
        deselectSelection();
    }

    private void pasteAt(Point screenPoint) {
        clickAction(Actions.PASTE_ACTION);
        clickAt(screenPoint);
        performLayout(SECOND_LINE);
        performLayout(THIRD_LINE);
    }

    private Key keyAt(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> ((KeyChangeElement) song().getLine(lineIndex).getElement(elementIndex)).getKey()));
    }

    private int lineCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLines().size()));
    }
}
