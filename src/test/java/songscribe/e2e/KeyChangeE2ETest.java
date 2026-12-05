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
import org.assertj.swing.fixture.DialogFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.KeyChangeDialog;

import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * Opens the Key Change dialog through each of its gestures on the {@value #FIXTURE} fixture, and
 * reads the keys and the elements of its lines.
 * <p>
 * The fixture's lines: line 1 in C; line 2 in A♭, holding C, D♭, a barline, a key change to D♭,
 * E♭, F; line 3 inheriting D♭, holding E♭, F, a barline, a key change to C, then six notes; line
 * 4 inheriting C.
 */
abstract class KeyChangeE2ETest extends E2ETest {

    protected static final String FIXTURE = "redundant-key-changes";

    protected static final int MIDDLE_STAFF_LINE = 0;

    protected static final int SECOND_LINE = 1;

    protected static final int THIRD_LINE = 2;

    protected static final int FOURTH_LINE = 3;

    protected static final int SECOND_NOTE = 1;

    /** The key change of lines 2 and 3, behind the barline at the index before it. */
    protected static final int MID_LINE_KEY_CHANGE = 3;

    /** The fifth element of lines 2 and 3, the first note after the line's key change. */
    protected static final int NOTE_AFTER_KEY_CHANGE = 4;

    /** A barline and a key change. */
    protected static final int STRANDED_ELEMENT_COUNT = 2;

    /** Double-clicks a line's header in select mode, which opens the dialog on the line's key. */
    protected DialogFixture openOnHeader(int lineIndex) {
        return doubleClickToOpen(staffHeaderPoint(lineIndex));
    }

    /** Double-clicks a mid-line key change in select mode, which opens the dialog on it. */
    protected DialogFixture openOnKeyChange(int lineIndex, int elementIndex) {
        return doubleClickToOpen(noteScreenPosition(lineIndex, elementIndex));
    }

    /**
     * Starts the Key Change action and clicks in front of an element, which opens the dialog on a
     * new key change at that position.
     */
    protected DialogFixture openAtNewPosition(int lineIndex, int elementIndex) {
        enterEditMode();
        clickAction(Actions.KEY_CHANGE_ACTION);
        clickAt(insertionPointBefore(lineIndex, elementIndex, MIDDLE_STAFF_LINE));

        return awaitDialog(KeyChangeDialog.class);
    }

    private DialogFixture doubleClickToOpen(Point screenPoint) {
        enterSelectMode();
        robot.click(screenPoint, LEFT_BUTTON, DOUBLE_CLICK);

        return awaitDialog(KeyChangeDialog.class);
    }

    protected static void choose(DialogFixture dialog, Key key) {
        dialog.comboBox(KeyChangeDialog.KEYS_COMBO).selectItem(Key.allKeys().indexOf(key));
    }

    protected static Key shownKey(DialogFixture dialog) {
        var combo = dialog.comboBox(KeyChangeDialog.KEYS_COMBO).target();

        return (Key) Objects.requireNonNull(GuiActionRunner.execute(combo::getSelectedItem));
    }

    /** Presses OK and lays out every line the edit can re-key. */
    protected void pressOk(DialogFixture dialog) {
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
        layOutEveryLine();
    }

    protected void undo() {
        clickAction(Actions.UNDO_ACTION);
        layOutEveryLine();
    }

    protected void redo() {
        clickAction(Actions.REDO_ACTION);
        layOutEveryLine();
    }

    private void layOutEveryLine() {
        var lineCount = Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLines().size()));

        for (var i = 0; i < lineCount; i++) {
            performLayout(i);
        }
    }

    protected Key runningKeyOf(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(lineIndex).getRunningKey()));
    }

    /** The key the line establishes itself, or {@code null} when it inherits one. */
    protected @Nullable Key ownKeyOf(int lineIndex) {
        return GuiActionRunner.execute(() -> song().getLine(lineIndex).getKey());
    }

    /** Each element of a line by its class, with the key of a key change. */
    protected List<String> elementsOf(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(lineIndex).getElements().stream()
            .map(element -> element instanceof KeyChangeElement keyChange
                ? describeKeyChange(keyChange.getKey())
                : element.getClass().getSimpleName())
            .toList()));
    }

    protected static String describeKeyChange(Key key) {
        return KeyChangeElement.class.getSimpleName() + " " + key;
    }
}
