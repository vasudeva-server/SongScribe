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

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.KeyChangeDialog;

/**
 * Drives the Key Change dialog through each of its gestures, and reads the keys of the song's lines.
 */
final class KeyChangeDriver {

    static final int SECOND_LINE = 1;

    static final int THIRD_LINE = 2;

    static final int FOURTH_LINE = 3;

    /** A barline and a key change. */
    static final int STRANDED_ELEMENT_COUNT = 2;

    private final AppDriver app;
    private final ScoreDriver score;
    private final DialogDriver dialogs;

    KeyChangeDriver(ScoreDriver score, DialogDriver dialogs) {
        app = score.app();
        this.score = score;
        this.dialogs = dialogs;
    }

    DialogFixture openOnHeader(int lineIndex) {
        return doubleClickToOpen(score.staffHeaderPoint(lineIndex));
    }

    DialogFixture openOnCautionary(int lineIndex) {
        return doubleClickToOpen(score.cautionaryPoint(lineIndex));
    }

    DialogFixture openOnKeyChange(ElementLocation location) {
        return doubleClickToOpen(score.elementScreenPoint(location));
    }

    DialogFixture openAtNewPosition(ElementLocation location) {
        score.enterEditMode();
        app.clickMenuItem(Actions.KEY_CHANGE_ACTION);
        app.clickAt(score.insertionPointBefore(location, ScoreDriver.MIDDLE_STAFF_LINE));

        return dialogs.awaitDialog(KeyChangeDialog.class);
    }

    private DialogFixture doubleClickToOpen(Point screenPoint) {
        score.enterSelectMode();
        app.doubleClickAt(screenPoint);

        return dialogs.awaitDialog(KeyChangeDialog.class);
    }

    static void choose(DialogFixture dialog, Key key) {
        dialog.comboBox(KeyChangeDialog.KEYS_COMBO).selectItem(Key.allKeys().indexOf(key));
    }

    static Key shownKey(DialogFixture dialog) {
        var combo = dialog.comboBox(KeyChangeDialog.KEYS_COMBO).target();

        return (Key) AppDriver.readOnEventThread(combo::getSelectedItem);
    }

    void pressOk(DialogFixture dialog) {
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));
    }

    Key runningKeyOf(int lineIndex) {
        return AppDriver.readOnEventThread(() -> score.song().getLine(lineIndex).getRunningKey());
    }

    /** The key the line establishes itself, or {@code null} when it inherits one. */
    @Nullable Key ownKeyOf(int lineIndex) {
        return GuiActionRunner.execute(() -> score.song().getLine(lineIndex).getKey());
    }

}
