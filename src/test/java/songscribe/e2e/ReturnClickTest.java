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

import org.junit.jupiter.api.Test;

import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The click that brings the application back from another one does nothing else, and the next click
 * acts as usual.
 */
class ReturnClickTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    @Test
    void testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var notesBefore = score.elementCount(LINE);
        var point = score.insertionPoint(LINE, ScoreDriver.MIDDLE_STAFF_LINE);

        app.returnFromOtherApplicationWithClickAt(point);
        assertThat(score.elementCount(LINE)).as("the click that brings the application back enters no note")
            .isEqualTo(notesBefore);

        app.clickAt(point);
        assertThat(score.elementCount(LINE)).as("the next click at the same point enters a note")
            .isEqualTo(notesBefore + 1);
    }
}
