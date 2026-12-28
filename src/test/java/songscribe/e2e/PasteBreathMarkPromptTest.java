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

import javax.swing.SwingUtilities;

import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A paste asks first when the clipboard starts with a breath mark and no note stands in front of the
 * place of the paste. "Remove &amp; paste" pastes the rest of the clipboard in one undo step, and Cancel
 * changes nothing. A paste that cannot go ahead with or without the breath mark shows an alert and
 * does not ask.
 */
class PasteBreathMarkPromptTest extends E2ETest {

    private static final SongFixture FIXTURE = SongFixture.BREATH_MARK_BETWEEN_NOTES;
    private static final SongFixture BARLINE_FIXTURE = SongFixture.BREATH_MARK_BEFORE_BARLINE;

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

    @Test
    void testALoneBreathMarkPastedBeforeTheFirstNoteShowsAnAlertAndKeepsPasteMode() {
        score.loadFixture(FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);
        score.copyWithShortcut(FIXTURE.at(Place.BREATH_MARK));

        try {
            score.startPaste();
            app.clickAt(score.insertionPointBefore(FIXTURE.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            dismissPasteAlert(dialogs.awaitAlert(), Strings.ALERT_PASTE_BREATH_MARK_NOT_HERE);

            assertThat(score.isPlacementPending()).as("the user can pick another point").isTrue();
            assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("nothing is pasted").isEqualTo(elementsBefore);
            undo.assertUnmodified(cleanTitle, "after the alert");
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testAPasteRefusedWithAndWithoutItsBreathMarkShowsOnlyTheAlertOfThePlace() {
        score.loadFixture(BARLINE_FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);
        copyTheBreathMarkAndTheBarline();

        try {
            score.startPaste();
            app.clickAt(score.insertionPointBefore(
                BARLINE_FIXTURE.at(Place.BREATH_MARK), ScoreDriver.MIDDLE_STAFF_LINE));

            dismissPasteAlert(dialogs.awaitAlert(), Strings.ALERT_PASTE_NOT_BEFORE_BREATH_MARK);

            assertThat(score.isPlacementPending()).as("the user can pick another point").isTrue();
            assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("nothing is pasted").isEqualTo(elementsBefore);
            undo.assertUnmodified(cleanTitle, "after the alert");
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testABreathMarkAndABarlinePastedOverTheFirstNoteShowAnAlertAndKeepTheSelection() {
        score.loadFixture(BARLINE_FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);
        copyTheBreathMarkAndTheBarline();
        score.selectNote(BARLINE_FIXTURE.at(Place.FIRST_NOTE));
        var selectionBefore = score.selection();

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().pasteAction);

        dismissPasteAlert(alert, Strings.ALERT_PASTE_BREATH_MARK_NOT_HERE);
        assertThat(score.selection()).as("the selection stays").isEqualTo(selectionBefore);
        assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("nothing changes").isEqualTo(elementsBefore);
        undo.assertUnmodified(cleanTitle, "after the alert");
    }

    @Test
    void testAPasteOverASelectionThatStartsWithABreathMarkAsksNothing() {
        score.loadFixture(FIXTURE);
        var cleanTitle = undo.cleanTitle();
        var typesBefore = score.elementTypes(ScoreDriver.FIRST_LINE);
        score.selectRange(FIXTURE.at(Place.BREATH_MARK), FIXTURE.at(Place.LAST_NOTE));
        app.pressShortcut(AppDriver.actions().copyAction);
        score.selectRange(FIXTURE.at(Place.BREATH_MARK), FIXTURE.at(Place.LAST_NOTE));

        // Queued, so that an alert this paste should not show fails the test and does not hold its thread.
        SwingUtilities.invokeLater(app.menuItemClick(AppDriver.actions().pasteAction));
        app.robot().waitForIdle();

        assertThat(dialogs.showingAlerts()).as("the breath mark stands where it did, so nothing is asked").isEmpty();
        assertThat(score.elementTypes(ScoreDriver.FIRST_LINE)).as("the copy replaces what it was copied from")
            .isEqualTo(typesBefore);
        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
    }

    private void copyTheBreathMarkAndTheBarline() {
        score.selectRange(BARLINE_FIXTURE.at(Place.BREATH_MARK), BARLINE_FIXTURE.at(Place.BARLINE));
        app.pressShortcut(AppDriver.actions().copyAction);
        score.deselectAll();
    }

    private void dismissPasteAlert(JOptionPaneFixture alert, String messageKey) {
        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_PASTE));
        assertThat(dialogs.messageOf(alert)).isEqualTo(Strings.get(messageKey));
        dialogs.dismissAlert(alert);
    }

    private JOptionPaneFixture pasteTheBreathMarkAndTheLastNoteBeforeTheFirstNote() {
        score.selectRange(FIXTURE.at(Place.BREATH_MARK), FIXTURE.at(Place.LAST_NOTE));
        app.pressShortcut(AppDriver.actions().copyAction);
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
