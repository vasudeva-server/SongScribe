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
class KeyChangeDialogTest extends KeyChangeE2ETest {

    /** A key that no line or key change of the fixture carries or strands. */
    private static final Key UNUSED_KEY = Key.TWO_SHARPS;

    /** Another such key, for a second edit. */
    private static final Key OTHER_UNUSED_KEY = Key.THREE_SHARPS;

    @Test
    void testTheComboListsEveryKeyAndOpensOnTheKeyInEffectInAPopupThatFitsTheScreen() {
        loadFixture(FIXTURE);

        var header = openOnHeader(SECOND_LINE);
        var keys = header.comboBox(KeyChangeDialog.KEYS_COMBO).target();
        assertThat(GuiActionRunner.execute(keys::getItemCount)).as("every key").isEqualTo(Key.allKeys().size());
        assertThat(shownKey(header)).as("a line's header shows its own key").isEqualTo(ownKeyOf(SECOND_LINE));
        requirePopupFitsTheScreenAndShowsTheKey(header, keys);
        cancel(header);

        var keyChange = openOnKeyChange(SECOND_LINE, MID_LINE_KEY_CHANGE);
        assertThat(shownKey(keyChange)).as("a mid-line key change shows its key").isEqualTo(keyChangeAt(SECOND_LINE));
        cancel(keyChange);

        var newPosition = openAtNewPosition(THIRD_LINE, SECOND_NOTE);
        assertThat(shownKey(newPosition))
            .as("a position with no key change shows the key it inherits")
            .isEqualTo(runningKeyOf(THIRD_LINE));
        cancel(newPosition);
    }

    @Test
    void testOnlyAKeyThatChangesTheLineWritesOneUndoStep() {
        loadFixture(FIXTURE);

        var cleanTitle = title();
        var lineKey = ownKeyOf(SECOND_LINE);
        assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = openOnHeader(SECOND_LINE);
        requireOkEnabled(unchanged);
        pressOk(unchanged);
        assertUnmodified(cleanTitle, "an unchanged OK writes nothing");

        var reverted = openOnHeader(SECOND_LINE);
        choose(reverted, UNUSED_KEY);
        requireOkEnabled(reverted);
        choose(reverted, Objects.requireNonNull(lineKey));
        pressOk(reverted);
        assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");

        var changed = openOnHeader(SECOND_LINE);
        choose(changed, UNUSED_KEY);
        pressOk(changed);
        assertThat(ownKeyOf(SECOND_LINE)).as("the line takes the chosen key").isEqualTo(UNUSED_KEY);
        assertOneUndoStep(Strings.ACTION_EDIT_OP_CHANGE_KEY, cleanTitle);
        assertThat(ownKeyOf(SECOND_LINE)).as("Undo restores the line's key").isEqualTo(lineKey);
    }

    @Test
    void testAMidLineKeyChangeIsChangedInPlaceAndTheLineThatInheritsFollows() {
        loadFixture(FIXTURE);

        var elements = elementsOf(THIRD_LINE);
        var original = keyChangeElementAt(THIRD_LINE);
        var inherited = runningKeyOf(FOURTH_LINE);

        var dialog = openOnKeyChange(THIRD_LINE, MID_LINE_KEY_CHANGE);
        choose(dialog, UNUSED_KEY);
        pressOk(dialog);

        assertThat(keyChangeElementAt(THIRD_LINE)).as("the key change keeps its identity").isSameAs(original);
        assertThat(keyChangeAt(THIRD_LINE)).as("the key change carries the new key").isEqualTo(UNUSED_KEY);
        assertThat(elementsOf(THIRD_LINE))
            .as("no second key change and no barline appear")
            .hasSameSizeAs(elements);
        assertThat(runningKeyOf(FOURTH_LINE)).as("the line that inherits takes the new key").isEqualTo(UNUSED_KEY);

        undo();
        assertThat(elementsOf(THIRD_LINE)).as("one Undo restores the key change").isEqualTo(elements);
        assertThat(runningKeyOf(FOURTH_LINE)).as("and the next line's key on the same Undo").isEqualTo(inherited);
        assertThat(canUndo()).as("the edit was one undo step").isFalse();
    }

    @Test
    void testAnInheritedKeyConfirmedOnTheHeaderBecomesTheLinesOwn() {
        loadFixture(FIXTURE);

        var inherited = runningKeyOf(THIRD_LINE);
        assertThat(ownKeyOf(THIRD_LINE)).as("line 3 inherits its key").isNull();

        var header = openOnHeader(THIRD_LINE);
        assertThat(shownKey(header)).as("the header shows the inherited key").isEqualTo(inherited);
        pressOk(header);

        assertThat(undoLabel())
            .as("OK on the shown key adds a key of the line's own")
            .isEqualTo(undoLabelOf(Strings.ACTION_EDIT_OP_ADD_KEY));
        assertThat(ownKeyOf(THIRD_LINE)).as("the line establishes the key").isEqualTo(inherited);

        var earlier = openOnKeyChange(SECOND_LINE, MID_LINE_KEY_CHANGE);
        choose(earlier, OTHER_UNUSED_KEY);
        pressOk(earlier);
        assertThat(runningKeyOf(THIRD_LINE))
            .as("a change to the key line 2 ends in no longer moves line 3")
            .isEqualTo(inherited);
    }

    /**
     * Opens the popup and checks that it fits the screen's usable bounds without covering the
     * whole screen, that it scrolls when it cannot show every key, and that it shows the selected
     * key without scrolling.
     */
    private void requirePopupFitsTheScreenAndShowsTheKey(DialogFixture dialog, JComboBox<?> keys) {
        dialog.comboBox(KeyChangeDialog.KEYS_COMBO).click();
        robot.waitForIdle();

        var popup = Objects.requireNonNull(GuiActionRunner.execute(
            () -> (ComboPopup) keys.getUI().getAccessibleChild(keys, 0)));
        var popupBounds = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var component = (Component) popup;

            return new Rectangle(component.getLocationOnScreen(), component.getSize());
        }));
        var screenBounds = Objects.requireNonNull(GuiActionRunner.execute(
            () -> keys.getGraphicsConfiguration().getBounds()));
        var usableBounds = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var configuration = keys.getGraphicsConfiguration();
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

        GuiActionRunner.execute(keys::hidePopup);
        robot.waitForIdle();
    }

    private void requireOkEnabled(DialogFixture dialog) {
        button(dialog, Strings.get(Strings.DIALOG_BUTTON_OK)).requireEnabled();
    }

    private void cancel(DialogFixture dialog) {
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    private KeyChangeElement keyChangeElementAt(int lineIndex) {
        return (KeyChangeElement) Objects.requireNonNull(
            GuiActionRunner.execute(() -> song().getLine(lineIndex).getElement(MID_LINE_KEY_CHANGE)));
    }

    private Key keyChangeAt(int lineIndex) {
        var keyChange = keyChangeElementAt(lineIndex);

        return Objects.requireNonNull(GuiActionRunner.execute(keyChange::getKey));
    }
}
