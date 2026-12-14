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
 * Deleting the sole line of a song shows a fresh line, which takes notes, and one Undo shows the
 * deleted line again. Which key and which terminal the fresh line
 * takes in each case is unit-tested in {@code LineDeletionTest}.
 */
class SoleLineDeletionTest extends E2ETest {

    /** One line in {@link Key#NO_ACCIDENTALS} with two notes. */
    private static final String SOLE_LINE_FIXTURE = "sole-line-in-c";

    private static final int SOLE_LINE = 0;

    private final UndoDriver undo = new UndoDriver(app, score);

    @Test
    void testDeletingTheSoleLineShowsAFreshLineAndOneUndoShowsTheLineAgain() {
        score.loadFixture(SOLE_LINE_FIXTURE);
        var elements = score.elementsOf(SOLE_LINE);

        deleteTheSoleLine();

        requireTheViewShowsOnlyTheSongsLine();
        assertThat(score.elementCount(SOLE_LINE)).as("the fresh line is empty").isZero();

        undo.undo();

        requireTheViewShowsOnlyTheSongsLine();
        assertThat(score.elementsOf(SOLE_LINE)).as("one Undo restores the line").isEqualTo(elements);
    }

    @Test
    void testAClickEntersANoteOnTheFreshLine() {
        score.loadFixture(SOLE_LINE_FIXTURE);

        deleteTheSoleLine();

        score.enterEditMode();
        score.buildNotes(Actions.QUARTER_NOTE_ACTION, ScoreDriver.MIDDLE_STAFF_LINE);
        assertThat(score.elementCount(SOLE_LINE)).as("a click enters a note on the fresh line").isEqualTo(1);
    }

    private void deleteTheSoleLine() {
        score.enterSelectMode();
        app.clickAt(score.staffHeaderPoint(SOLE_LINE));
        app.clickAction(Actions.DELETE_ACTION);
    }

    private void requireTheViewShowsOnlyTheSongsLine() {
        GuiActionRunner.execute(() -> {
            assertThat(score.song().getLines()).as("the song has one line").hasSize(1);
            assertThat(Objects.requireNonNull(score.scoreView().getLineComponent(SOLE_LINE)).getLine())
                .as("the view shows that line")
                .isSameAs(score.song().getLine(SOLE_LINE));
        });
    }
}
