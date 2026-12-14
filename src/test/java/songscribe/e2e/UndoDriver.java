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

import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;

import songscribe.Strings;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;
import songscribe.undo.UndoHistory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives Undo and Redo, and reads the undo step and the modified state of the document.
 */
final class UndoDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    UndoDriver(AppDriver app, ScoreDriver score) {
        this.app = app;
        this.score = score;
    }

    /** Clicks Undo and lays out every line that the step can change. */
    void undo() {
        app.clickAction(Actions.UNDO_ACTION);
        score.layOutEveryLine();
    }

    /** Clicks Redo and lays out every line that the step can change. */
    void redo() {
        app.clickAction(Actions.REDO_ACTION);
        score.layOutEveryLine();
    }

    private static UndoHistory history() {
        return MainFrame.getInstance().getScoreView().getUndoHistory();
    }

    static boolean canUndo() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> history().canUndo()));
    }

    static boolean isModified() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> history().isModified()));
    }

    static String undoLabel() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> history().undoLabel()));
    }

    /** The undo label of a step that records the operation {@code opKey} names. */
    static String undoLabelOf(String opKey) {
        return Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, Strings.get(opKey));
    }

    static String title() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> MainFrame.getInstance().getTitle()));
    }

    /**
     * Asserts that the document has no undo step and shows {@code cleanTitle}, the title it had
     * when it was clean.
     */
    static void assertUnmodified(String cleanTitle, String description) {
        assertThat(canUndo()).as(description + ": no undo step").isFalse();
        assertThat(title()).as(description + ": no unsaved-changes mark").isEqualTo(cleanTitle);
    }

    /**
     * Asserts that the top undo step records {@code opKey} and the document is modified, then
     * undoes it and asserts that it was the only step since {@code cleanTitle} showed.
     */
    void assertOneUndoStep(String opKey, String cleanTitle) {
        assertThat(undoLabel()).as("the commit adds an undo step").isEqualTo(undoLabelOf(opKey));
        assertThat(title()).as("the commit marks the document modified").isNotEqualTo(cleanTitle);

        app.clickAction(Actions.UNDO_ACTION);
        assertUnmodified(cleanTitle, "one Undo takes the commit back");
    }
}
