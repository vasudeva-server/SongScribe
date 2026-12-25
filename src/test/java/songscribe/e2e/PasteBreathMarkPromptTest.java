/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.e2e;

import java.util.stream.Stream;

import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A paste asks first when the clipboard starts with a breath mark and no note stands in front of the
 * place of the paste. "Remove &amp; paste" pastes the rest of the clipboard in one undo step, and Cancel
 * changes nothing.
 */
class PasteBreathMarkPromptTest extends E2ETest {

    private static final SongFixture FIXTURE = SongFixture.BREATH_MARK_BETWEEN_NOTES;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testRemoveAndPastePastesTheNoteWithoutTheBreathMarkInOneUndoStep() {
        score.loadFixture(FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var typesBefore = score.elementTypes(ScoreDriver.FIRST_LINE);
        var copiedNote = FIXTURE.at(Place.LAST_NOTE);
        var copiedPosition = staffPositionOf(copiedNote);
        assertThat(copiedPosition).as("the two notes of the fixture differ in pitch")
            .isNotEqualTo(staffPositionOf(FIXTURE.at(Place.FIRST_NOTE)));
        var typesAfterPaste = Stream.concat(
            Stream.of(typesBefore.get(copiedNote.elementIndex())), typesBefore.stream()).toList();

        try {
            dialogs.pressButtonWithKey(
                pasteTheBreathMarkAndTheLastNoteBeforeTheFirstNote(), Strings.BUTTON_REMOVE_AND_PASTE);

            assertThat(score.elementTypes(ScoreDriver.FIRST_LINE))
                .as("one note, and no breath mark, is pasted before the first note")
                .isEqualTo(typesAfterPaste);
            assertThat(staffPositionOf(FIXTURE.at(Place.FIRST_NOTE))).as("the pasted note is the copied one")
                .isEqualTo(copiedPosition);

            undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
            assertThat(score.elementTypes(ScoreDriver.FIRST_LINE)).as("one Undo restores the line")
                .isEqualTo(typesBefore);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testCancelChangesNothing() {
        score.loadFixture(FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);

        try {
            dialogs.pressCancel(pasteTheBreathMarkAndTheLastNoteBeforeTheFirstNote());

            assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("nothing is pasted").isEqualTo(elementsBefore);
            undo.assertUnmodified(cleanTitle, "after Cancel");
        } finally {
            score.cancelPendingPlacement();
        }
    }

    private JOptionPaneFixture pasteTheBreathMarkAndTheLastNoteBeforeTheFirstNote() {
        score.selectRange(FIXTURE.at(Place.BREATH_MARK), FIXTURE.at(Place.LAST_NOTE));
        app.pressShortcut(Actions.COPY_ACTION);
        score.deselectAll();

        score.startPaste();
        app.clickAt(score.insertionPointBefore(FIXTURE.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

        var prompt = dialogs.awaitAlert();
        prompt.requireTitle(Strings.get(Strings.CONFIRM_TITLE_PASTE));
        assertThat(dialogs.messageOf(prompt)).isEqualTo(Strings.get(Strings.CONFIRM_PASTE_LEADING_BREATH_MARK));

        return prompt;
    }

    private StaffPosition staffPositionOf(ElementLocation note) {
        var element = (NoteElement) score.elementsOf(note.lineIndex()).get(note.elementIndex());

        return AppDriver.readOnEventThread(element::getStaffPosition);
    }
}
