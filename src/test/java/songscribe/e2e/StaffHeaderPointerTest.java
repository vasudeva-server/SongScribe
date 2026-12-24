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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * Over the clef and the key signature of a line, the pointer shows no preview note and places no
 * paste, and a drag that ends there selects back to the line's first note.
 */
class StaffHeaderPointerTest extends E2ETest {

    private static final SongFixture SONG = SongFixture.THREE_NOTES;

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testThePreviewNoteLeavesWhenThePointerEntersTheHeader() {
        score.loadFixture(SONG);
        score.enterEditMode();

        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        app.pause();
        assertThat(score.previewHover()).as("the preview shows past the last note").isNotNull();

        app.robot().moveMouse(score.staffHeaderPoint(FIRST_LINE));
        app.pause();
        assertThat(score.previewHover()).as("the preview does not show over the header").isNull();
    }

    @Test
    void testAClickInTheHeaderPlacesNoPaste() {
        score.loadFixture(SONG);
        var cleanTitle = undo.cleanTitle();
        var notesBefore = score.elementCount(FIRST_LINE);
        score.selectNote(SONG.at(Place.FIRST_NOTE));
        app.pressShortcut(Actions.COPY_ACTION);
        score.deselectAll();

        try {
            app.clickMenuItem(Actions.PASTE_ACTION);
            assertThat(score.isPlacementPending()).as("the paste starts paste mode").isTrue();

            app.clickAt(score.staffHeaderPoint(FIRST_LINE));

            assertThat(score.isPlacementPending()).as("the paste still waits for its place").isTrue();
            assertThat(score.elementCount(FIRST_LINE)).as("nothing is pasted").isEqualTo(notesBefore);
            undo.assertUnmodified(cleanTitle, "a click in the header");
        } finally {
            if (score.isPlacementPending()) {
                app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
            }
        }
    }

    @Test
    void testADragFromPastTheLastNoteIntoTheHeaderSelectsEveryNote() {
        score.loadFixture(SONG);
        score.enterSelectMode();

        app.robot().pressMouse(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE), LEFT_BUTTON);
        app.pause();

        try {
            app.robot().moveMouse(score.elementScreenPoint(SONG.at(Place.SECOND_NOTE)));
            app.pause();
            app.robot().moveMouse(score.staffHeaderPoint(FIRST_LINE));
            app.pause();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }

        var selection = AppDriver.readOnEventThread(() -> score.scoreView().getSelection());
        var lastIndex = AppDriver.readOnEventThread(
            () -> score.song().getLine(FIRST_LINE).effectiveElementCount() - 1);
        assertThat(selection.range().begin()).as("from the first note").isZero();
        assertThat(selection.range().end()).as("to the last note").isEqualTo(lastIndex);
    }
}
