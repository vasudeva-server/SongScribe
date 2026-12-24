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
import java.awt.Rectangle;
import java.awt.Toolkit;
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
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.KeyChangeDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Key Change dialog's combo, its popup, and its commit through each gesture that opens it.
 * Which keys count as a change is unit-tested in {@code KeyChangeSiteTest}; which key changes an
 * edit strands is in {@link KeyMoveStrandsKeyChangeTest}.
 */
class KeyChangeDialogTest extends E2ETest {

    /** A key that no line or key change of the fixture carries or strands. */
    private static final Key UNUSED_KEY = Key.TWO_SHARPS;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testTheComboListsEveryKeyInAPopupThatFitsTheScreen() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var header = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        var combo = header.comboBox(KeyChangeDialog.KEYS_COMBO).target();
        assertThat(GuiActionRunner.execute(combo::getItemCount)).as("every key").isEqualTo(Key.allKeys().size());
        requirePopupFitsTheScreenAndShowsTheKey(header, combo);
        cancel(header);
    }

    @Test
    void testTheDialogOpensOnTheOwnKeyOfALinesHeader() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var header = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        assertThat(KeyChangeDriver.shownKey(header))
            .as("a line's header shows its own key")
            .isEqualTo(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE));
        cancel(header);
    }

    @Test
    void testTheDialogOpensOnTheNextLinesKeyFromTheCautionaryAtALinesEnd() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cautionary = keys.openOnCautionary(ScoreDriver.FIRST_LINE);
        assertThat(KeyChangeDriver.shownKey(cautionary))
            .as("the cautionary at the end of a line shows the next line's own key")
            .isEqualTo(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE));
        cancel(cautionary);
    }

    @Test
    void testTheDialogOpensOnTheKeyOfAMidLineKeyChange() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var location = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_SECOND_LINE);
        var keyChange = keys.openOnKeyChange(location);
        assertThat(KeyChangeDriver.shownKey(keyChange))
            .as("a mid-line key change shows its key")
            .isEqualTo(keyChangeAt(location));
        cancel(keyChange);
    }

    @Test
    void testTheDialogOpensOnTheInheritedKeyAtANewPosition() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var newPosition = keys.openAtNewPosition(SongFixture.REDUNDANT_KEY_CHANGES.at(Place.SECOND_NOTE_OF_THIRD_LINE));
        assertThat(KeyChangeDriver.shownKey(newPosition))
            .as("a position with no key change shows the key it inherits")
            .isEqualTo(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE));
        cancel(newPosition);
    }

    @Test
    void testAnUnchangedOkWritesNothing() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        requireOkEnabled(unchanged);
        keys.pressOk(unchanged);
        undo.assertUnmodified(cleanTitle, "an unchanged OK writes nothing");
    }

    @Test
    void testAChangedAndRevertedOkWritesNothing() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        var lineKey = keys.ownKeyOf(KeyChangeDriver.SECOND_LINE);

        var reverted = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        KeyChangeDriver.choose(reverted, UNUSED_KEY);
        requireOkEnabled(reverted);
        KeyChangeDriver.choose(reverted, Objects.requireNonNull(lineKey));
        keys.pressOk(reverted);
        undo.assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
    }

    @Test
    void testAKeyThatChangesTheLineWritesOneUndoStep() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var cleanTitle = undo.cleanTitle();
        var lineKey = keys.ownKeyOf(KeyChangeDriver.SECOND_LINE);

        var changed = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        KeyChangeDriver.choose(changed, UNUSED_KEY);
        keys.pressOk(changed);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("the line takes the chosen key").isEqualTo(UNUSED_KEY);
        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_CHANGE_KEY, cleanTitle);
        assertThat(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE)).as("Undo restores the line's key").isEqualTo(lineKey);
    }

    @Test
    void testAMidLineKeyChangeIsChangedInPlaceAndTheLineThatInheritsFollows() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);

        var elements = score.elementsOf(KeyChangeDriver.THIRD_LINE);
        var location = SongFixture.REDUNDANT_KEY_CHANGES.at(Place.KEY_CHANGE_OF_THIRD_LINE);
        var original = keyChangeElementAt(location);
        var inherited = keys.runningKeyOf(KeyChangeDriver.FOURTH_LINE);

        var dialog = keys.openOnKeyChange(location);
        KeyChangeDriver.choose(dialog, UNUSED_KEY);
        keys.pressOk(dialog);

        assertThat(keyChangeElementAt(location))
            .as("the key change keeps its identity")
            .isSameAs(original);
        assertThat(keyChangeAt(location)).as("the key change carries the new key").isEqualTo(UNUSED_KEY);
        assertThat(score.elementsOf(KeyChangeDriver.THIRD_LINE))
            .as("no second key change and no barline appear")
            .hasSameSizeAs(elements);
        assertThat(keys.runningKeyOf(KeyChangeDriver.FOURTH_LINE))
            .as("the line that inherits takes the new key")
            .isEqualTo(UNUSED_KEY);

        undo.undo();
        assertThat(score.elementsOf(KeyChangeDriver.THIRD_LINE)).as("one Undo restores the key change").isEqualTo(elements);
        assertThat(keys.runningKeyOf(KeyChangeDriver.FOURTH_LINE))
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
        var usableBounds = AppDriver.readOnEventThread(() -> {
            var configuration = combo.getGraphicsConfiguration();
            var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
            var bounds = configuration.getBounds();

            return new Rectangle(
                bounds.x + insets.left,
                bounds.y + insets.top,
                bounds.width - insets.left - insets.right,
                bounds.height - insets.top - insets.bottom);
        });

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

    private void cancel(DialogFixture dialog) {
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    private KeyChangeElement keyChangeElementAt(ElementLocation location) {
        return (KeyChangeElement) AppDriver.readOnEventThread(() -> score.song().elementAt(location));
    }

    private Key keyChangeAt(ElementLocation location) {
        var keyChange = keyChangeElementAt(location);

        return AppDriver.readOnEventThread(keyChange::getKey);
    }
}
