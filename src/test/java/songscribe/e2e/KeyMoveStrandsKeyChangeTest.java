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
import java.util.List;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.dom.BarElement;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The score edits that move a key and leave a mid-line key change restating the key already in
 * effect: deleting a line and pasting a key change. Each removes the stranded key change with the
 * barline in front of it, and one Undo restores what the edit removed. Which key changes a move
 * strands is unit-tested in {@code KeyChangeStrandingTest}.
 * <p>
 * The fixture's lines: line 1 in C; line 2 in A♭, holding C, D♭, a barline, a key change to D♭,
 * E♭, F; line 3 inheriting D♭, holding E♭, F, a barline, a key change to C, then six notes; line
 * 4 inheriting C.
 */
class KeyMoveStrandsKeyChangeTest extends E2ETest {

    private static final String FIXTURE = "redundant-key-changes";

    private static final int MIDDLE_STAFF_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    private static final int SECOND_NOTE = 1;

    /** The fifth element of lines 2 and 3, the first note after the line's key change. */
    private static final int NOTE_AFTER_KEY_CHANGE = 4;

    /** A barline and a key change. */
    private static final int STRANDED_ELEMENT_COUNT = 2;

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

    private int lineCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLines().size()));
    }

    private Key runningKeyOf(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(lineIndex).getRunningKey()));
    }

    /** Each element of a line by its class, with the key of a key change. */
    private List<String> elementsOf(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(lineIndex).getElements().stream()
            .map(element -> element instanceof KeyChangeElement keyChange
                ? describeKeyChange(keyChange.getKey())
                : element.getClass().getSimpleName())
            .toList()));
    }

    private static String describeKeyChange(Key key) {
        return KeyChangeElement.class.getSimpleName() + " " + key;
    }
}
