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

    UndoDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    void undo() {
        app.clickMenuItem(Actions.UNDO_ACTION);
    }

    void redo() {
        app.clickMenuItem(Actions.REDO_ACTION);
    }

    private UndoHistory history() {
        return score.scoreView().getUndoHistory();
    }

    boolean canUndo() {
        return AppDriver.readOnEventThread(() -> history().canUndo());
    }

    boolean isModified() {
        return AppDriver.readOnEventThread(() -> history().isModified());
    }

    String undoLabel() {
        return AppDriver.readOnEventThread(() -> history().undoLabel());
    }

    static String undoLabelOf(String opKey) {
        return Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, Strings.get(opKey));
    }

    private String title() {
        return AppDriver.readOnEventThread(() -> MainFrame.getInstance().getTitle());
    }

    /** The title of the window now, for a document that is unmodified. */
    CleanTitle cleanTitle() {
        return new CleanTitle(title());
    }

    void assertTitleClean(CleanTitle cleanTitle, String description) {
        assertThat(title()).as(description + ": no unsaved-changes mark").isEqualTo(cleanTitle.text());
    }

    void assertTitleModified(CleanTitle cleanTitle, String description) {
        assertThat(title()).as(description + ": the unsaved-changes mark shows").isNotEqualTo(cleanTitle.text());
    }

    void assertUnmodified(CleanTitle cleanTitle, String description) {
        assertThat(canUndo()).as(description + ": no undo step").isFalse();
        assertTitleClean(cleanTitle, description);
    }

    void assertOneUndoStep(String opKey, CleanTitle cleanTitle) {
        assertThat(undoLabel()).as("the commit adds an undo step").isEqualTo(undoLabelOf(opKey));
        assertThat(title()).as("the commit marks the document modified").isNotEqualTo(cleanTitle.text());

        undo();
        assertUnmodified(cleanTitle, "one Undo takes the commit back");
    }
}
