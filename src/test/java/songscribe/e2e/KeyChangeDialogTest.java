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
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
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
    private final UndoDriver undo = new UndoDriver(app, score);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testTheComboListsEveryKeyInAPopupThatFitsTheScreen() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var header = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        var combo = header.comboBox(KeyChangeDialog.KEYS_COMBO).target();
        assertThat(GuiActionRunner.execute(combo::getItemCount)).as("every key").isEqualTo(Key.allKeys().size());
        requirePopupFitsTheScreenAndShowsTheKey(header, combo);
        cancel(header);
    }

    @Test
    void testTheDialogOpensOnTheOwnKeyOfALinesHeader() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var header = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        assertThat(KeyChangeDriver.shownKey(header))
            .as("a line's header shows its own key")
            .isEqualTo(keys.ownKeyOf(KeyChangeDriver.SECOND_LINE));
        cancel(header);
    }

    @Test
    void testTheDialogOpensOnTheKeyOfAMidLineKeyChange() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var keyChange = keys.openOnKeyChange(KeyChangeDriver.SECOND_LINE, KeyChangeDriver.MID_LINE_KEY_CHANGE);
        assertThat(KeyChangeDriver.shownKey(keyChange))
            .as("a mid-line key change shows its key")
            .isEqualTo(keyChangeAt(KeyChangeDriver.SECOND_LINE));
        cancel(keyChange);
    }

    @Test
    void testTheDialogOpensOnTheInheritedKeyAtANewPosition() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var newPosition = keys.openAtNewPosition(KeyChangeDriver.THIRD_LINE, KeyChangeDriver.SECOND_NOTE);
        assertThat(KeyChangeDriver.shownKey(newPosition))
            .as("a position with no key change shows the key it inherits")
            .isEqualTo(keys.runningKeyOf(KeyChangeDriver.THIRD_LINE));
        cancel(newPosition);
    }

    @Test
    void testAnUnchangedOkWritesNothing() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var cleanTitle = UndoDriver.title();
        UndoDriver.assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        requireOkEnabled(unchanged);
        keys.pressOk(unchanged);
        UndoDriver.assertUnmodified(cleanTitle, "an unchanged OK writes nothing");
    }

    @Test
    void testAChangedAndRevertedOkWritesNothing() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var cleanTitle = UndoDriver.title();
        var lineKey = keys.ownKeyOf(KeyChangeDriver.SECOND_LINE);

        var reverted = keys.openOnHeader(KeyChangeDriver.SECOND_LINE);
        KeyChangeDriver.choose(reverted, UNUSED_KEY);
        requireOkEnabled(reverted);
        KeyChangeDriver.choose(reverted, Objects.requireNonNull(lineKey));
        keys.pressOk(reverted);
        UndoDriver.assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
    }

    @Test
    void testAKeyThatChangesTheLineWritesOneUndoStep() {
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var cleanTitle = UndoDriver.title();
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
        score.loadFixture(KeyChangeDriver.FIXTURE);

        var elements = score.elementsOf(KeyChangeDriver.THIRD_LINE);
        var original = keyChangeElementAt(KeyChangeDriver.THIRD_LINE);
        var inherited = keys.runningKeyOf(KeyChangeDriver.FOURTH_LINE);

        var dialog = keys.openOnKeyChange(KeyChangeDriver.THIRD_LINE, KeyChangeDriver.MID_LINE_KEY_CHANGE);
        KeyChangeDriver.choose(dialog, UNUSED_KEY);
        keys.pressOk(dialog);

        assertThat(keyChangeElementAt(KeyChangeDriver.THIRD_LINE))
            .as("the key change keeps its identity")
            .isSameAs(original);
        assertThat(keyChangeAt(KeyChangeDriver.THIRD_LINE)).as("the key change carries the new key").isEqualTo(UNUSED_KEY);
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
        assertThat(UndoDriver.canUndo()).as("the edit was one undo step").isFalse();
    }

    private void requirePopupFitsTheScreenAndShowsTheKey(DialogFixture dialog, JComboBox<?> combo) {
        dialog.comboBox(KeyChangeDialog.KEYS_COMBO).click();
        app.robot().waitForIdle();

        var popup = Objects.requireNonNull(GuiActionRunner.execute(
            () -> (ComboPopup) combo.getUI().getAccessibleChild(combo, 0)));
        var popupBounds = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var component = (Component) popup;

            return new Rectangle(component.getLocationOnScreen(), component.getSize());
        }));
        var screenBounds = Objects.requireNonNull(GuiActionRunner.execute(
            () -> combo.getGraphicsConfiguration().getBounds()));
        var usableBounds = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var configuration = combo.getGraphicsConfiguration();
            var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
            var bounds = configuration.getBounds();

            return new Rectangle(
                bounds.x + insets.left,
                bounds.y + insets.top,
                bounds.width - insets.left - insets.right,
                bounds.height - insets.top - insets.bottom);
        }));

        assertThat(usableBounds.contains(popupBounds))
            .as("the popup %s fits the usable bounds %s", popupBounds, usableBounds)
            .isTrue();
        assertThat(popupBounds.height).as("the popup does not cover the screen").isLessThan(screenBounds.height);

        JList<?> list = popup.getList();
        var first = Objects.requireNonNull(GuiActionRunner.execute(list::getFirstVisibleIndex));
        var last = Objects.requireNonNull(GuiActionRunner.execute(list::getLastVisibleIndex));
        var selected = Objects.requireNonNull(GuiActionRunner.execute(list::getSelectedIndex));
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

    private KeyChangeElement keyChangeElementAt(int lineIndex) {
        return (KeyChangeElement) Objects.requireNonNull(
            GuiActionRunner.execute(() -> score.song().getLine(lineIndex).getElement(KeyChangeDriver.MID_LINE_KEY_CHANGE)));
    }

    private Key keyChangeAt(int lineIndex) {
        var keyChange = keyChangeElementAt(lineIndex);

        return Objects.requireNonNull(GuiActionRunner.execute(keyChange::getKey));
    }
}
