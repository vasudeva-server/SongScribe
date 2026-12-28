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

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import java.util.Objects;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.ComboPopup;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.BarElement;
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.KeyChangeDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Key Change dialog's combo, its popup, and its commit through each gesture that opens it, and
 * the edits that move a key and leave a mid-line key change restating the key already in effect:
 * deleting a line, pasting a key change, and each commit of the dialog. Each such edit removes the
 * stranded key change with the barline in front of it, and one Undo restores what the edit removed.
 * Which keys count as a change is unit-tested in {@code KeyChangeSiteTest}; which key changes a move
 * strands in {@code KeyChangeStrandingTest}.
 */
class KeyChangeTest extends E2ETest {

    /** A key that no line or key change of the fixture carries or strands. */
    private static final Key UNUSED_KEY = Key.TWO_SHARPS;

    /** The two notes of a copied run that also holds a barline and a key change. */
    private static final int NOTES_IN_COPIED_RUN = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testAKeyThatALineHasNoRoomForShowsAnAlertAndWritesNothing() {
        score.loadFixture(SongFixture.OVERFULL_LINE);
        dialogs.dismissOverflowWarning();
        var lineKey = keys.ownKeyOf(ScoreDriver.FIRST_LINE);

        var dialog = keys.openOnHeader(ScoreDriver.FIRST_LINE);
        KeyChangeDriver.choose(dialog, UNUSED_KEY);
        var alert = dialogs.awaitAlertFromButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
        assertThat(dialogs.messageOf(alert)).as("the alert says that the key pushes a line past the margin")
            .isEqualTo(Strings.get(Strings.ERROR_LINE_FULL_KEY_CHANGE));
        dialogs.dismissAlert(alert);

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(keys.ownKeyOf(ScoreDriver.FIRST_LINE)).as("nothing is written").isEqualTo(lineKey);
        dialogs.pressCancel(dialog);
        assertThat(undo.isModified()).as("the refusal leaves an undo step").isFalse();
    }

    @Test
    void testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var lineCount = score.lineCount();
        var secondLine = score.elementsOf(ScoreDriver.SECOND_LINE);
        var thirdLine = score.elementsOf(ScoreDriver.THIRD_LINE);

        score.selectLine(ScoreDriver.SECOND_LINE);
        app.clickMenuItem(AppDriver.actions().deleteAction);

        assertThat(score.lineCount()).as("the selected line is deleted").isEqualTo(lineCount - 1);
        assertThat(keys.runningKeyOf(ScoreDriver.SECOND_LINE))
            .as("the line after the deleted one takes the key of the line before it")
            .isEqualTo(Key.NO_ACCIDENTALS);
        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("its key change to C, now restating the key in effect, goes with its barline")
            .hasSize(thirdLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(KeyChangeElement.class::isInstance)
            .noneMatch(BarElement.class::isInstance);

        undo.undo();

        assertThat(score.lineCount()).as("one Undo restores the deleted line").isEqualTo(lineCount);
        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE)).as("the deleted line returns as it was").isEqualTo(secondLine);
        assertThat(score.elementsOf(ScoreDriver.THIRD_LINE))
            .as("the removed key change and its barline return on the same Undo")
            .isEqualTo(thirdLine);
        assertThat(keys.runningKeyOf(ScoreDriver.THIRD_LINE)).as("the line after it inherits D♭ again").isEqualTo(Key.FIVE_FLATS);
    }

    @Test
    void testAPastedKeyChangeThatRestatesTheRunningKeyIsDroppedWithItsBarlineAndOneUndoRemovesThePastedNotes() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLineBefore = score.elementsOf(ScoreDriver.SECOND_LINE);
        var secondLineSize = secondLineBefore.size();

        copyRun(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_SECOND_LINE),
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.NOTE_AFTER_KEY_CHANGE_OF_SECOND_LINE));
        pasteAt(score.insertionPoint(ScoreDriver.SECOND_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("a key change to D♭ pasted where D♭ is already running is dropped with its barline")
            .hasSize(secondLineSize + NOTES_IN_COPIED_RUN)
            .filteredOn(KeyChangeElement.class::isInstance)
            .hasSize(1);

        undo.undo();

        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("one Undo removes the pasted notes, which are all that landed")
            .isEqualTo(secondLineBefore);
    }

    @Test
    void testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrandsAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var thirdLineBefore = score.elementsOf(ScoreDriver.THIRD_LINE);

        copyRun(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE),
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.NOTE_AFTER_KEY_CHANGE_OF_THIRD_LINE));
        pasteAt(score.insertionPointBefore(
            SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE), ScoreDriver.MIDDLE_STAFF_LINE));

        var thirdLine = score.elementsOf(ScoreDriver.THIRD_LINE);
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

        assertThat(score.elementsOf(ScoreDriver.THIRD_LINE))
            .as("one Undo removes the pasted run and restores the stranded key change and its barline")
            .isEqualTo(thirdLineBefore);
    }

    @Test
    void testALineKeyThatStrandsItsKeyChangeRemovesItAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLine = score.elementsOf(ScoreDriver.SECOND_LINE);
        var lineKey = keys.ownKeyOf(ScoreDriver.SECOND_LINE);
        var strandedKey = keyChangeAt(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));

        var dialog = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        KeyChangeDriver.choose(dialog, strandedKey);
        dialogs.pressOk(dialog);

        var remainingCount = secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT;
        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("the key change that restates the new line key goes with its barline")
            .hasSize(remainingCount)
            .noneMatch(KeyChangeElement.class::isInstance)
            .noneMatch(BarElement.class::isInstance);
        assertThat(keys.ownKeyOf(ScoreDriver.SECOND_LINE)).as("the line takes the chosen key").isEqualTo(strandedKey);
        assertThat(keys.runningKeyOf(ScoreDriver.THIRD_LINE)).as("the next line still inherits it").isEqualTo(strandedKey);

        undo.undo();
        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE)).as("one Undo restores the key change and its barline").isEqualTo(secondLine);
        assertThat(keys.ownKeyOf(ScoreDriver.SECOND_LINE)).as("and the line key").isEqualTo(lineKey);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();

        undo.redo();
        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE)).as("Redo removes them again").hasSize(remainingCount);
        assertThat(keys.ownKeyOf(ScoreDriver.SECOND_LINE)).as("Redo sets the line key again").isEqualTo(strandedKey);
    }

    @Test
    void testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollowsAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLine = score.elementsOf(ScoreDriver.SECOND_LINE);
        var keyInFront = Objects.requireNonNull(keys.ownKeyOf(ScoreDriver.SECOND_LINE));

        var dialog = keys.openOnKeyChange(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));
        KeyChangeDriver.choose(dialog, keyInFront);
        dialogs.pressOk(dialog);

        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("the key change is removed with its barline rather than rewritten")
            .hasSize(secondLine.size() - KeyChangeDriver.STRANDED_ELEMENT_COUNT)
            .noneMatch(KeyChangeElement.class::isInstance);
        assertThat(keys.runningKeyOf(ScoreDriver.THIRD_LINE)).as("the next line inherits the key in front").isEqualTo(keyInFront);

        undo.undo();

        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
            .as("one Undo restores the key change and its barline")
            .isEqualTo(secondLine);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();
    }

    @Test
    void testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLineAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var secondLineBefore = score.elementsOf(ScoreDriver.SECOND_LINE);
        var secondLineSize = secondLineBefore.size();
        var laterKey = keyChangeAt(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE));

        var secondNote = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_SECOND_LINE);
        var dialog = keys.openAtNewPosition(secondNote);
        KeyChangeDriver.choose(dialog, laterKey);
        dialogs.pressOk(dialog);

        var secondLine = score.elementsOf(ScoreDriver.SECOND_LINE);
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

        assertThat(score.elementsOf(ScoreDriver.SECOND_LINE))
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
        score.selectRange(first, last);
        app.clickMenuItem(AppDriver.actions().copyAction);
        score.deselectAll();
    }

    private void pasteAt(Point screenPoint) {
        app.clickMenuItem(AppDriver.actions().pasteAction);
        app.clickAt(screenPoint);
    }

    @Test
    void testTheComboListsEveryKeyInAPopupThatFitsTheScreen() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var header = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        var combo = header.comboBox(KeyChangeDialog.KEYS_COMBO).target();
        assertThat(GuiActionRunner.execute(combo::getItemCount)).as("every key").isEqualTo(Key.allKeys().size());
        requirePopupFitsTheScreenAndShowsTheKey(header, combo);
        dialogs.pressCancel(header);
    }

    @Test
    void testTheDialogOpensOnTheOwnKeyOfALinesHeader() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var header = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        assertThat(KeyChangeDriver.shownKey(header))
            .as("a line's header shows its own key")
            .isEqualTo(keys.ownKeyOf(ScoreDriver.SECOND_LINE));
        dialogs.pressCancel(header);
    }

    @Test
    void testTheDialogOpensOnTheNextLinesKeyFromTheCautionaryAtALinesEnd() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cautionary = keys.openOnCautionary(ScoreDriver.FIRST_LINE);
        assertThat(KeyChangeDriver.shownKey(cautionary))
            .as("the cautionary at the end of a line shows the next line's own key")
            .isEqualTo(keys.ownKeyOf(ScoreDriver.SECOND_LINE));
        dialogs.pressCancel(cautionary);
    }

    @Test
    void testTheDialogOpensOnTheKeyOfAMidLineKeyChange() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var location = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE);
        var keyChange = keys.openOnKeyChange(location);
        assertThat(KeyChangeDriver.shownKey(keyChange))
            .as("a mid-line key change shows its key")
            .isEqualTo(keyChangeAt(location));
        dialogs.pressCancel(keyChange);
    }

    @Test
    void testTheDialogOpensOnTheInheritedKeyAtANewPosition() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var newPosition = keys.openAtNewPosition(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE));
        assertThat(KeyChangeDriver.shownKey(newPosition))
            .as("a position with no key change shows the key it inherits")
            .isEqualTo(keys.runningKeyOf(ScoreDriver.THIRD_LINE));
        dialogs.pressCancel(newPosition);
    }

    @Test
    void testAnUnchangedOkWritesNothing() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        requireOkEnabled(unchanged);
        dialogs.pressOk(unchanged);
        undo.assertUnmodified(cleanTitle, "an unchanged OK writes nothing");
    }

    @Test
    void testAChangedAndRevertedOkWritesNothing() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        var lineKey = keys.ownKeyOf(ScoreDriver.SECOND_LINE);

        var reverted = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        KeyChangeDriver.choose(reverted, UNUSED_KEY);
        requireOkEnabled(reverted);
        KeyChangeDriver.choose(reverted, Objects.requireNonNull(lineKey));
        dialogs.pressOk(reverted);
        undo.assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
    }

    @Test
    void testAKeyThatChangesTheLineWritesOneUndoStep() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        var lineKey = keys.ownKeyOf(ScoreDriver.SECOND_LINE);

        var changed = keys.openOnHeader(ScoreDriver.SECOND_LINE);
        KeyChangeDriver.choose(changed, UNUSED_KEY);
        dialogs.pressOk(changed);
        assertThat(keys.ownKeyOf(ScoreDriver.SECOND_LINE)).as("the line takes the chosen key").isEqualTo(UNUSED_KEY);
        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_CHANGE_KEY, cleanTitle);
        assertThat(keys.ownKeyOf(ScoreDriver.SECOND_LINE)).as("Undo restores the line's key").isEqualTo(lineKey);
    }

    @Test
    void testAMidLineKeyChangeIsChangedInPlaceAndTheLineThatInheritsFollows() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var elements = score.elementsOf(ScoreDriver.THIRD_LINE);
        var location = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_THIRD_LINE);
        var original = keyChangeElementAt(location);
        var inherited = keys.runningKeyOf(ScoreDriver.FOURTH_LINE);

        var dialog = keys.openOnKeyChange(location);
        KeyChangeDriver.choose(dialog, UNUSED_KEY);
        dialogs.pressOk(dialog);

        assertThat(keyChangeElementAt(location))
            .as("the key change keeps its identity")
            .isSameAs(original);
        assertThat(keyChangeAt(location)).as("the key change carries the new key").isEqualTo(UNUSED_KEY);
        assertThat(score.elementsOf(ScoreDriver.THIRD_LINE))
            .as("no second key change and no barline appear")
            .hasSameSizeAs(elements);
        assertThat(keys.runningKeyOf(ScoreDriver.FOURTH_LINE))
            .as("the line that inherits takes the new key")
            .isEqualTo(UNUSED_KEY);

        undo.undo();
        assertThat(score.elementsOf(ScoreDriver.THIRD_LINE)).as("one Undo restores the key change").isEqualTo(elements);
        assertThat(keys.runningKeyOf(ScoreDriver.FOURTH_LINE))
            .as("and the next line's key on the same Undo")
            .isEqualTo(inherited);
        assertThat(undo.canUndo()).as("the edit was one undo step").isFalse();
    }

    private void requirePopupFitsTheScreenAndShowsTheKey(DialogFixture dialog, JComboBox<?> combo) {
        dialog.comboBox(KeyChangeDialog.KEYS_COMBO).click();
        app.robot().waitForIdle();

        var popup = AppDriver.readOnEventThread(() -> (ComboPopup) combo.getUI().getAccessibleChild(combo, 0));
        var popupBounds = AppDriver.readOnEventThread(() -> {
            var component = (Component) popup;

            return new Rectangle(component.getLocationOnScreen(), component.getSize());
        });
        var usableBounds = AppDriver.readOnEventThread(
            () -> AppDriver.usableScreenBounds(combo.getGraphicsConfiguration()));

        assertThat(usableBounds.contains(popupBounds))
            .as("the popup %s fits the usable bounds %s", popupBounds, usableBounds)
            .isTrue();

        JList<?> list = popup.getList();
        var first = AppDriver.readOnEventThread(list::getFirstVisibleIndex);
        var last = AppDriver.readOnEventThread(list::getLastVisibleIndex);
        var selected = AppDriver.readOnEventThread(list::getSelectedIndex);
        assertThat(selected).as("the key in effect shows without scrolling").isBetween(first, last);

        if (last - first + 1 < Key.allKeys().size()) {
            var scrolls = GuiActionRunner.execute(() -> {
                var scrollPane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, list);

                return scrollPane.getVerticalScrollBar().isVisible();
            });
            assertThat(scrolls).as("a popup that cannot show every key scrolls").isTrue();
        }

        GuiActionRunner.execute(combo::hidePopup);
        app.robot().waitForIdle();
    }

    private void requireOkEnabled(DialogFixture dialog) {
        dialogs.button(dialog, Strings.get(Strings.DIALOG_BUTTON_OK)).requireEnabled();
    }

    private KeyChangeElement keyChangeElementAt(ElementLocation location) {
        return (KeyChangeElement) AppDriver.readOnEventThread(() -> score.song().elementAt(location));
    }

    private Key keyChangeAt(ElementLocation location) {
        var keyChange = keyChangeElementAt(location);

        return AppDriver.readOnEventThread(keyChange::getKey);
    }
}
