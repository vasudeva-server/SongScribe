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
class KeyMoveStrandsKeyChangeTest extends E2ETest {

    /** The two notes of a copied run that also holds a barline and a key change. */
    private static final int NOTES_IN_COPIED_RUN = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app, score);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var lineCount = lineCount();
        var secondLine = keys.describeElements(KeyChangeDriver.SECOND_LINE);
        var thirdLine = keys.describeElements(KeyChangeDriver.THIRD_LINE);

        score.enterSelectMode();
        app.clickAt(score.staffHeaderPoint(KeyChangeDriver.SECOND_LINE));
        app.clickAction(Actions.DELETE_ACTION);

        assertThat(lineCount()).as("the selected line is deleted").isEqualTo(lineCount - 1);
        assertThat(keys.runningKeyOf(KeyChangeDriver.SECOND_LINE))
            .as("the line after the deleted one takes the key of the line before it")
            .isEqualTo(Key.NO_ACCIDENTALS);
        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE))
            .as("its key change to C, now restating the key in effect, goes with its barline")
            .hasSize(thirdLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .noneMatch(element -> element.equals(BarElement.class.getSimpleName()));

        undo.undo();

        assertThat(lineCount()).as("one Undo restores the deleted line").isEqualTo(lineCount);
        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE)).as("the deleted line returns as it was").isEqualTo(secondLine);
        assertThat(keys.describeElements(KeyChangeDriver.THIRD_LINE))
            .as("the removed key change and its barline return on the same Undo")
            .isEqualTo(thirdLine);
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the line after it inherits D♭ again").isEqualTo(Key.FIVE_FLATS);
    }

    @Test
    void testAPastedKeyChangeThatRestatesTheRunningKeyIsDroppedWithItsBarline() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var secondLineSize = keys.describeElements(KeyChangeDriver.SECOND_LINE).size();

        copyRun(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.SECOND_NOTE, KeyChangeDriver.NOTE_AFTER_KEY_CHANGE);
        pasteAt(score.insertionPoint(KeyChangeDriver.SECOND_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE))
            .as("a key change to D♭ pasted where D♭ is already running is dropped with its barline")
            .hasSize(secondLineSize + NOTES_IN_COPIED_RUN)
            .filteredOn(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .hasSize(1);
    }

    @Test
    void testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrands() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        copyRun(KeyChangeDriver.THIRD_LINE, KeyChangeDriver.SECOND_NOTE, KeyChangeDriver.NOTE_AFTER_KEY_CHANGE);
        pasteAt(score.insertionPointBefore(KeyChangeDriver.THIRD_LINE, KeyChangeDriver.SECOND_NOTE, ScoreDriver.MIDDLE_STAFF_LINE));

        var thirdLine = keys.describeElements(KeyChangeDriver.THIRD_LINE);
        var keyChanges = thirdLine.stream()
            .filter(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .toList();
        assertThat(keyChanges)
            .as("the pasted key change to C lands, and the original one it strands goes")
            .containsExactly(KeyChangeDriver.describeKeyChange(Key.NO_ACCIDENTALS));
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
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var secondLine = keys.describeElements(KeyChangeDriver.SECOND_LINE);
        var lineKey = keys.ownKeyOf(KeyChangeDriver.SECOND_LINE);
        var strandedKey = keyAt(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.MID_LINE_KEY_CHANGE);

        var dialog = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        KeyChangeDriver.choose(dialog, strandedKey);
        keys.pressOk(dialog);

        var stranded = secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT;
        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE))
            .as("the key change that restates the new line key goes with its barline")
            .hasSize(stranded)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .noneMatch(element -> element.equals(BarElement.class.getSimpleName()));
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("the line takes the chosen key").isEqualTo(strandedKey);
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the next line still inherits it").isEqualTo(strandedKey);

        undo.undo();
        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE)).as("one Undo restores the key change and its barline").isEqualTo(secondLine);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("and the line key").isEqualTo(lineKey);
        assertThat(UndoDriver.canUndo()).as("the edit was one undo step").isFalse();

        undo.redo();
        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE)).as("Redo removes them again").hasSize(stranded);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("Redo sets the line key again").isEqualTo(strandedKey);
    }

    @Test
    void testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollows() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var secondLine = keys.describeElements(KeyChangeDriver.SECOND_LINE);
        var keyInFront = Objects.requireNonNull(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE));

        var dialog = keys.openOnKeyChange(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.MID_LINE_KEY_CHANGE);
        KeyChangeDriver.choose(dialog, keyInFront);
        keys.pressOk(dialog);

        assertThat(keys.describeElements(KeyChangeDriver.SECOND_LINE))
            .as("the key change is removed with its barline rather than rewritten")
            .hasSize(secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(element -> element.startsWith(KeyChangeElement.class.getSimpleName()));
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the next line inherits the key in front").isEqualTo(keyInFront);
    }

    @Test
    void testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLine() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var secondLineSize = keys.describeElements(KeyChangeDriver.SECOND_LINE).size();
        var laterKey = keyAt(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.MID_LINE_KEY_CHANGE);

        var dialog = keys.openAtNewPosition(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.SECOND_NOTE);
        KeyChangeDriver.choose(dialog, laterKey);
        keys.pressOk(dialog);

        var secondLine = keys.describeElements(KeyChangeDriver.SECOND_LINE);
        var keyChanges = secondLine.stream()
            .filter(element -> element.startsWith(KeyChangeElement.class.getSimpleName()))
            .toList();
        assertThat(keyChanges)
            .as("exactly one key change to that key stays on the line")
            .containsExactly(KeyChangeDriver.describeKeyChange(laterKey));
        assertThat(secondLine.get(secondLine.indexOf(keyChanges.getFirst()) - 1))
            .as("the new key change lands with a barline of its own")
            .isEqualTo(BarElement.class.getSimpleName());
        assertThat(secondLine.indexOf(keyChanges.getFirst()))
            .as("the key change that stays is the new one, behind the barline placed before the second note")
            .isEqualTo(KeyChangeDriver.SECOND_NOTE + 1);
        assertThat(secondLine)
            .as("the stranded key change goes with its barline")
            .hasSize(secondLineSize)
            .filteredOn(element -> element.equals(BarElement.class.getSimpleName()))
            .hasSize(1);
    }

    /** Selects the run from one note to another on a line and copies it. */
    private void copyRun(int lineIndex, int firstElementIndex, int lastElementIndex) {
        score.enterSelectMode();
        app.clickAt(score.noteScreenPosition(lineIndex, firstElementIndex));
        app.shiftClickAt(score.noteScreenPosition(lineIndex, lastElementIndex));
        app.clickAction(Actions.COPY_ACTION);
        ScoreDriver.deselectSelection();
    }

    private void pasteAt(Point screenPoint) {
        app.clickAction(Actions.PASTE_ACTION);
        app.clickAt(screenPoint);
        score.performLayout(KeyChangeDriver.SECOND_LINE);
        score.performLayout(KeyChangeDriver.THIRD_LINE);
    }

    private Key keyAt(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> ((KeyChangeElement) score.song().getLine(lineIndex).getElement(elementIndex)).getKey()));
    }

    private int lineCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> score.song().getLines().size()));
    }
}
