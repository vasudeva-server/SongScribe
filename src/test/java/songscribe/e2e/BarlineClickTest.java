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

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.FitRefusals;
import songscribe.ui.action.ToggleNotationAction;
import songscribe.ui.component.score.PreviewElementOverlay;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A click with a barline or a repeat. A repeat that then stands directly beside its opposite leaves
 * one sign, whether the click is on an element or in a space; which signs join is unit-tested. A
 * click with a double barline on the single barline that a cautionary key signature draws replaces
 * it, and a click with a single barline on that double barline changes it back. A right repeat
 * takes the place of the song's final barline, by a click or on the selected barline, when the line
 * has room for it, also where the final barline is the only element of the song. The Undo step of a
 * barline applied to a selection is named for the barline that it replaces.
 */
class BarlineClickTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote() {
        score.loadFixture(SongFixture.NOTE_BETWEEN_REPEATS);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(FIRST_LINE);

        score.selectRepeat(ElementType.REPEAT_LEFT);
        app.clickAt(score.elementScreenPoint(SongFixture.NOTE_BETWEEN_REPEATS.at(Place.FIRST_NOTE_AFTER_REPEAT)));

        assertThat(score.elementTypes(FIRST_LINE)).as("the note is gone and the two repeats are one").containsExactly(
            ElementType.CROTCHET, ElementType.REPEAT_LEFT_RIGHT, ElementType.REPEAT_LEFT, ElementType.CROTCHET);

        undo.undo();

        undo.assertUnmodified(cleanTitle, "one Undo takes the click back");
        assertThat(score.elementsOf(FIRST_LINE)).as("Undo restores the note and the repeat").isEqualTo(elementsBefore);
    }

    @Test
    void testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas() {
        score.loadFixture(SongFixture.NOTE_BETWEEN_REPEATS);

        score.selectRepeat(ElementType.REPEAT_LEFT);
        app.clickAt(score.insertionPointAfter(
            SongFixture.NOTE_BETWEEN_REPEATS.at(Place.REPEAT), ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementTypes(FIRST_LINE)).as("the two repeats are one").containsExactly(
            ElementType.CROTCHET, ElementType.REPEAT_LEFT_RIGHT, ElementType.CROTCHET, ElementType.REPEAT_LEFT,
            ElementType.CROTCHET);
        var undoLabel = undo.undoLabel();

        app.pressKey(ToggleNotationAction.FALL_KEYSTROKE);

        assertThat(hasAnySlide()).as("no note has a fall").isFalse();
        assertThat(undo.undoLabel()).as("the key adds no undo step").isEqualTo(undoLabel);
    }

    private boolean hasAnySlide() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).getElements().stream()
            .anyMatch(element -> element instanceof NoteElement note && note.getSlide() != null));
    }

    @Test
    void testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack() {
        score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);
        score.enterEditMode();
        var typesBefore = elementTypesWithFinalBarline();
        var barline = new ElementLocation(FIRST_LINE, typesBefore.size());

        score.selectBarline(ElementType.DOUBLE_BARLINE);
        app.clickAt(score.cautionaryBarlinePoint(FIRST_LINE));
        assertThat(elementTypesWithFinalBarline())
            .as("the line ends in the double barline")
            .hasSize(typesBefore.size() + 1)
            .endsWith(ElementType.DOUBLE_BARLINE);

        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.elementScreenPoint(barline));
        assertThat(elementTypesWithFinalBarline())
            .as("the single barline takes the place of the double one")
            .hasSize(typesBefore.size() + 1)
            .endsWith(ElementType.SINGLE_BARLINE);

        undo.undo();
        undo.undo();
        assertThat(elementTypesWithFinalBarline()).as("two Undos restore the line").isEqualTo(typesBefore);
    }

    @Test
    void testARightRepeatClickedOnTheFinalBarlineReplacesItAndOneUndoRestoresIt() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var terminal = terminalLocation();

        score.selectRepeat(ElementType.REPEAT_RIGHT);
        app.clickAt(score.elementScreenPoint(terminal));

        assertThat(elementTypesWithFinalBarline())
            .as("the song ends in the right repeat")
            .hasSize(terminal.elementIndex() + 1)
            .endsWith(ElementType.REPEAT_RIGHT);

        undo.undo();

        undo.assertUnmodified(cleanTitle, "one Undo takes the click back");
        assertThat(elementTypesWithFinalBarline())
            .as("Undo restores the final barline")
            .endsWith(ElementType.FINAL_DOUBLE_BARLINE);
    }

    @Test
    void testTheSelectedFinalBarlineBecomesARightRepeatAndBackAndTwoUndosRestoreIt() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        score.selectNote(terminalLocation());

        app.clickToolbarButton(ScoreDriver.repeatAction(ElementType.REPEAT_RIGHT));
        assertThat(elementTypesWithFinalBarline())
            .as("the song ends in the right repeat")
            .endsWith(ElementType.REPEAT_RIGHT);

        app.clickBarlineButton(AppDriver.actions().finalDoubleBarlineAction);
        assertThat(elementTypesWithFinalBarline())
            .as("the song ends in the final barline again")
            .endsWith(ElementType.FINAL_DOUBLE_BARLINE);

        undo.undo();
        assertThat(elementTypesWithFinalBarline())
            .as("one Undo brings the right repeat back")
            .endsWith(ElementType.REPEAT_RIGHT);

        undo.undo();
        undo.assertUnmodified(cleanTitle, "two Undos restore the song");
    }

    @Test
    void testARightRepeatOverTheOnlyElementOfASongShowsItsPreviewAndReplacesTheFinalBarline() {
        score.newSong();
        var finalBarline = score.elementScreenPoint(new ElementLocation(FIRST_LINE, 0));

        score.selectRepeat(ElementType.REPEAT_RIGHT);
        app.robot().moveMouse(finalBarline);
        app.pause();

        assertThat(app.showingComponentsOf(PreviewElementOverlay.class)).as("the preview shows").hasSize(1);

        app.clickAt(finalBarline);

        assertThat(elementTypesWithFinalBarline())
            .as("the song holds the right repeat alone")
            .containsExactly(ElementType.REPEAT_RIGHT);
    }

    @Test
    void testARightRepeatClickedOnTheFinalBarlineOfAFullLineShowsAnAlertAndChangesNothing() {
        score.loadFixture(SongFixture.FULL_TO_FINAL_BARLINE);
        score.enterEditMode();
        var filled = score.elementsOf(FIRST_LINE);
        var undoLabel = undo.undoLabel();

        score.selectRepeat(ElementType.REPEAT_RIGHT);
        app.clickAt(score.elementScreenPoint(terminalLocation()));
        var alert = dialogs.awaitAlert();
        assertThat(dialogs.messageOf(alert)).as("the alert says that this line has no room for a repeat")
            .isEqualTo(FitRefusals.elementDoesNotFit(ElementType.REPEAT_RIGHT.kind()).resolve());
        dialogs.dismissAlert(alert);
        app.pause();

        assertThat(score.elementsOf(FIRST_LINE))
            .as("the final barline stays")
            .containsExactlyElementsOf(filled);
        assertThat(undo.undoLabel()).as("the refusal leaves no undo step").isEqualTo(undoLabel);
    }

    @Test
    void testABarlineAppliedToANoteAndABarlineNamesItsUndoStepAsAChangeOfBarline() {
        var fixture = SongFixture.BARLINE_BETWEEN_NOTES;
        score.loadFixture(fixture);
        var typesBefore = elementTypesWithFinalBarline();
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.BARLINE));

        app.clickBarlineButton(ScoreDriver.barlineAction(ElementType.DOUBLE_BARLINE));

        assertThat(score.elementTypes(FIRST_LINE).get(fixture.at(Place.BARLINE).elementIndex()))
            .as("the barline is replaced")
            .isEqualTo(ElementType.DOUBLE_BARLINE);
        assertThat(undo.undoLabel())
            .as("the step is named for the barline that changed")
            .isEqualTo(UndoDriver.undoLabelOf(Strings.ACTION_EDIT_OP_CHANGE_BARLINE));

        undo.undo();

        assertThat(elementTypesWithFinalBarline()).as("one Undo restores the line").isEqualTo(typesBefore);
    }

    /** The place of the barline that ends a song of one line. */
    private ElementLocation terminalLocation() {
        return new ElementLocation(FIRST_LINE, score.elementCount(FIRST_LINE));
    }

    private List<ElementType> elementTypesWithFinalBarline() {
        return score.elementsOf(FIRST_LINE).stream().map(StaffElement::getType).toList();
    }
}
