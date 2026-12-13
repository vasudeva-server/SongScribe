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
import org.junit.jupiter.api.Test;

import songscribe.dom.Key;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Deleting the sole line of a song shows a fresh line in the key of the deleted one, which takes
 * notes, and one Undo shows the deleted line again. Which key and which terminal the fresh line
 * takes in each case is unit-tested in {@code LineDeletionTest}.
 */
class SoleLineDeletionTest extends KeyChangeE2ETest {

    private static final int SOLE_LINE = 0;

    @Test
    void testDeletingTheSoleLineShowsAFreshLineInItsKeyAndOneUndoShowsTheLineAgain() {
        resetSong();
        performLayout(SOLE_LINE);
        var chosenKey = Key.NO_ACCIDENTALS;
        assertThat(chosenKey).as("the line gets a key other than the default").isNotEqualTo(Key.DEFAULT);
        var dialog = openOnHeader(SOLE_LINE);
        choose(dialog, chosenKey);
        pressOk(dialog);
        enterEditMode();
        buildNotes(Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        var elements = elementsOf(SOLE_LINE);

        enterSelectMode();
        clickAt(staffHeaderPoint(SOLE_LINE));
        clickAction(Actions.DELETE_ACTION);

        requireTheViewShowsOnlyTheSongsLine();
        assertThat(effectiveElementCount()).as("the fresh line is empty").isZero();
        assertThat(ownKeyOf(SOLE_LINE)).as("the fresh line takes the key of the deleted one").isEqualTo(chosenKey);

        undo();

        requireTheViewShowsOnlyTheSongsLine();
        assertThat(elementsOf(SOLE_LINE)).as("one Undo restores the line").isEqualTo(elements);
        assertThat(ownKeyOf(SOLE_LINE)).as("the line has its key again").isEqualTo(chosenKey);

        redo();
        enterEditMode();
        buildNotes(Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        assertThat(effectiveElementCount()).as("a click enters a note on the fresh line").isEqualTo(1);
    }

    private void requireTheViewShowsOnlyTheSongsLine() {
        GuiActionRunner.execute(() -> {
            assertThat(song().getLines()).as("the song has one line").hasSize(1);
            assertThat(Objects.requireNonNull(scoreView().getLineComponent(SOLE_LINE)).getLine())
                .as("the view shows that line")
                .isSameAs(song().getLine(SOLE_LINE));
        });
    }

    private int effectiveElementCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(SOLE_LINE).effectiveElementCount()));
    }
}
