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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;

/** What the keys of the score do to the selected notes. */
class SelectionKeysTest extends E2ETest {

    private static final KeyStroke LEFT = KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0);

    private static final KeyStroke RIGHT = KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0);

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    private final UndoDriver undo = new UndoDriver(app);

    @Test
    void testTheArrowKeysMoveTheSelectionAcrossALineBreak() {
        var fixture = SongFixture.TWO_LINES_OF_TWO_NOTES;
        score.loadFixture(fixture);
        var lastOfFirstLine = fixture.at(Place.LAST_NOTE_OF_FIRST_LINE);
        score.selectNote(lastOfFirstLine);

        app.pressKey(RIGHT);
        var firstOfSecondLine = fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        assertSelected(firstOfSecondLine, firstOfSecondLine, "Right goes to the first note of the line below");

        app.pressKey(LEFT);
        assertSelected(lastOfFirstLine, lastOfFirstLine, "Left goes back to the last note of the line above");
    }

    @Test
    void testShiftAndAnArrowKeyExtendTheSelectionAndTakeTheExtensionBack() {
        var fixture = SongFixture.TWO_LINES_OF_TWO_NOTES;
        score.loadFixture(fixture);
        var first = fixture.at(Place.FIRST_NOTE);
        score.selectNote(first);

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.SHIFT_DOWN_MASK));
        assertSelected(first, fixture.at(Place.LAST_NOTE_OF_FIRST_LINE), "Shift-Right adds the next note");

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.SHIFT_DOWN_MASK));
        assertSelected(first, first, "Shift-Left takes it out again");
    }

    @Test
    void testTheUpArrowOnASelectedLineRaisesItsNotesAndOneUndoPutsThemBack() {
        var fixture = SongFixture.TWO_LINES_OF_TWO_NOTES;
        score.loadFixture(fixture);
        var first = fixture.at(Place.FIRST_NOTE);
        var last = fixture.at(Place.LAST_NOTE_OF_FIRST_LINE);
        var firstStart = score.staffPositionOf(first).value();
        var lastStart = score.staffPositionOf(last).value();
        score.selectLine(first.lineIndex());

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0));
        assertThat(score.staffPositionOf(first).value()).as("the first note of the line rises")
            .isEqualTo(firstStart - 1);
        assertThat(score.staffPositionOf(last).value()).as("the last note of the line rises")
            .isEqualTo(lastStart - 1);

        undo.undo();
        assertThat(score.staffPositionOf(first).value()).as("Undo puts the first note back").isEqualTo(firstStart);
        assertThat(score.staffPositionOf(last).value()).as("Undo puts the last note back").isEqualTo(lastStart);
    }

    @Test
    void testReturnOpensTheLyricEditorOnTheSelectedNote() {
        var fixture = SongFixture.TWO_LINES_OF_TWO_NOTES;
        score.loadFixture(fixture);
        var note = fixture.at(Place.FIRST_NOTE);
        score.selectNote(note);

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

        lyrics.assertEditorOn(note, "Return opens the editor on the selected note");
        lyrics.closeEditor();
    }

    private void assertSelected(ElementLocation first, ElementLocation last, String promise) {
        var selection = score.selection();
        assertThat(selection).as(promise).isNotNull();
        var line = AppDriver.readOnEventThread(() -> score.song().getLine(first.lineIndex()));
        assertThat(selection.line()).as(promise).isSameAs(line);
        assertThat(selection.range().begin()).as(promise).isEqualTo(first.elementIndex());
        assertThat(selection.range().end()).as(promise).isEqualTo(last.elementIndex());
    }
}
