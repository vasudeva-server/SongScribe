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

import org.junit.jupiter.api.Test;

import songscribe.dom.BarElement;
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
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
    private final UndoDriver undo = new UndoDriver(score);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var lineCount = lineCount();
        var secondLine = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var thirdLine = score.elementsOf(KeyChangeDriver.THIRD_LINE);

        score.enterSelectMode();
        app.clickAt(score.staffHeaderPoint(KeyChangeDriver.SECOND_LINE));
        app.clickMenuItem(Actions.DELETE_ACTION);

        assertThat(lineCount()).as("the selected line is deleted").isEqualTo(lineCount - 1);
        assertThat(keys.runningKeyOf(KeyChangeDriver.SECOND_LINE))
            .as("the line after the deleted one takes the key of the line before it")
            .isEqualTo(Key.NO_ACCIDENTALS);
        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("its key change to C, now restating the key in effect, goes with its barline")
            .hasSize(thirdLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(KeyChangeElement.class::isInstance)
            .noneMatch(BarElement.class::isInstance);

        undo.undo();

        assertThat(lineCount()).as("one Undo restores the deleted line").isEqualTo(lineCount);
        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE)).as("the deleted line returns as it was").isEqualTo(secondLine);
        assertThat(score.elementsOf(KeyChangeDriver.THIRD_LINE))
            .as("the removed key change and its barline return on the same Undo")
            .isEqualTo(thirdLine);
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the line after it inherits D♭ again").isEqualTo(Key.FIVE_FLATS);
    }

    @Test
    void testAPastedKeyChangeThatRestatesTheRunningKeyIsDroppedWithItsBarlineAndOneUndoRemovesThePastedNotes() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLineBefore = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var secondLineSize = secondLineBefore.size();

        copyRun(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_SECOND_LINE),
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.NOTE_AFTER_KEY_CHANGE_OF_SECOND_LINE));
        pasteAt(score.insertionPoint(KeyChangeDriver.SECOND_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("a key change to D♭ pasted where D♭ is already running is dropped with its barline")
            .hasSize(secondLineSize + NOTES_IN_COPIED_RUN)
            .filteredOn(KeyChangeElement.class::isInstance)
            .hasSize(1);

        undo.undo();

        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("one Undo removes the pasted notes, which are all that landed")
            .isEqualTo(secondLineBefore);
    }

    @Test
    void testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrandsAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var thirdLineBefore = score.elementsOf(KeyChangeDriver.THIRD_LINE);

        copyRun(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE),
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.NOTE_AFTER_KEY_CHANGE_OF_THIRD_LINE));
        pasteAt(score.insertionPointBefore(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE), ScoreDriver.MIDDLE_STAFF_LINE));

        var thirdLine = score.elementsOf(KeyChangeDriver.THIRD_LINE);
        var keyChanges = keyChangesIn(thirdLine);
        assertThat(keyChanges)
            .as("the pasted key change to C lands, and the original one it strands goes")
            .extracting(KeyChangeElement::getKey)
            .containsExactly(Key.NO_ACCIDENTALS);
        assertThat(thirdLine.get(thirdLine.indexOf(keyChanges.getFirst()) - 1))
            .as("the pasted key change lands with its barline")
            .isInstanceOf(BarElement.class);
        assertThat(thirdLine)
            .as("the original key change's barline goes with it")
            .filteredOn(BarElement.class::isInstance)
            .hasSize(1);

        undo.undo();

        assertThat(score.elementsOf(KeyChangeDriver.THIRD_LINE))
            .as("one Undo removes the pasted run and restores the stranded key change and its barline")
            .isEqualTo(thirdLineBefore);
    }

    @Test
    void testALineKeyThatStrandsItsKeyChangeRemovesItAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLine = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var lineKey =keys.ownKeyOf(KeyChangeDriver.SECOND_LINE);
        var strandedKey = keyAt(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));

        var dialog = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        KeyChangeDriver.choose(dialog, strandedKey);
        keys.pressOk(dialog);

        var stranded = secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT;
        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("the key change that restates the new line key goes with its barline")
            .hasSize(stranded)
            .noneMatch(KeyChangeElement.class::isInstance)
            .noneMatch(BarElement.class::isInstance);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("the line takes the chosen key").isEqualTo(strandedKey);
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the next line still inherits it").isEqualTo(strandedKey);

        undo.undo();
        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE)).as("one Undo restores the key change and its barline").isEqualTo(secondLine);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("and the line key").isEqualTo(lineKey);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();

        undo.redo();
        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE)).as("Redo removes them again").hasSize(stranded);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("Redo sets the line key again").isEqualTo(strandedKey);
    }

    @Test
    void testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollowsAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLine = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var keyInFront = Objects.requireNonNull(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE));

        var dialog = keys.openOnKeyChange(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));
        KeyChangeDriver.choose(dialog, keyInFront);
        keys.pressOk(dialog);

        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("the key change is removed with its barline rather than rewritten")
            .hasSize(secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(KeyChangeElement.class::isInstance);
        assertThat(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE)).as("the next line inherits the key in front").isEqualTo(keyInFront);

        undo.undo();

        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("one Undo restores the key change and its barline")
            .isEqualTo(secondLine);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();
    }

    @Test
    void testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLineAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLineBefore = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var secondLineSize = secondLineBefore.size();
        var laterKey = keyAt(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));

        var secondNote = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_SECOND_LINE);
        var dialog = keys.openAtNewPosition(secondNote);
        KeyChangeDriver.choose(dialog, laterKey);
        keys.pressOk(dialog);

        var secondLine = score.elementsOf(KeyChangeDriver.SECOND_LINE);
        var keyChanges = keyChangesIn(secondLine);
        assertThat(keyChanges)
            .as("exactly one key change to that key stays on the line")
            .extracting(KeyChangeElement::getKey)
            .containsExactly(laterKey);
        assertThat(secondLine.get(secondLine.indexOf(keyChanges.getFirst()) - 1))
            .as("the new key change lands with a barline of its own")
            .isInstanceOf(BarElement.class);
        assertThat(secondLine.indexOf(keyChanges.getFirst()))
            .as("the key change that stays is the new one, behind the barline placed before the second note")
            .isEqualTo(secondNote.elementIndex() + 1);
        assertThat(secondLine)
            .as("the stranded key change goes with its barline")
            .hasSize(secondLineSize)
            .filteredOn(BarElement.class::isInstance)
            .hasSize(1);

        undo.undo();

        assertThat(score.elementsOf(KeyChangeDriver.SECOND_LINE))
            .as("one Undo removes the new key change and restores the stranded one with its barline")
            .isEqualTo(secondLineBefore);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();
    }

    private static List<KeyChangeElement> keyChangesIn(List<StaffElement> elements) {
        return elements.stream()
            .filter(KeyChangeElement.class::isInstance)
            .map(KeyChangeElement.class::cast)
            .toList();
    }

    /** Selects the run from {@code first} to {@code last}, two notes of one line, and copies it. */
    private void copyRun(ElementLocation first, ElementLocation last) {
        score.enterSelectMode();
        app.clickAt(score.elementScreenPoint(first));
        app.shiftClickAt(score.elementScreenPoint(last));
        app.clickMenuItem(Actions.COPY_ACTION);
        score.deselectAll();
    }

    private void pasteAt(Point screenPoint) {
        app.clickMenuItem(Actions.PASTE_ACTION);
        app.clickAt(screenPoint);
    }

    private Key keyAt(ElementLocation keyChangeLocation) {
        return AppDriver.readOnEventThread(() -> ((KeyChangeElement) score.song().elementAt(keyChangeLocation)).getKey());
    }

    private int lineCount() {
        return AppDriver.readOnEventThread(() -> score.song().getLines().size());
    }
}
