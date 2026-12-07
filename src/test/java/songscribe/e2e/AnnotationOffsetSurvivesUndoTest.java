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

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * An annotation that a document placed by hand keeps its user y offset when the note it sits on is
 * edited and the edit is undone and redone, and when its text is changed in the annotation dialog,
 * rather than taking the position the layout computes. That the offset survives a save and a load
 * is unit-tested in {@code MusicXmlAnnotationTest}.
 */
class AnnotationOffsetSurvivesUndoTest extends AttachmentDialogE2ETest {

    @Test
    void testAHandPlacedOffsetSurvivesAnEditUndoRedoAndUndo() {
        loadFixture(HAND_PLACED_ANNOTATION);

        var placed = offset();
        assertThat(placed).as("the fixture places the annotation by hand").isNotZero();

        selectNote(LINE, ANNOTATED_NOTE);
        clickAction(Actions.FLIP_STEM_DIRECTION_ACTION);
        performLayout(LINE);
        assertThat(canUndo()).as("the stem flip edits the annotated note").isTrue();
        assertThat(offset()).as("after the edit").isEqualTo(placed);

        clickAction(Actions.UNDO_ACTION);
        performLayout(LINE);
        assertThat(canUndo()).as("Undo takes the edit back").isFalse();
        assertThat(offset()).as("after Undo").isEqualTo(placed);

        clickAction(Actions.REDO_ACTION);
        performLayout(LINE);
        assertThat(offset()).as("after Redo").isEqualTo(placed);

        clickAction(Actions.UNDO_ACTION);
        performLayout(LINE);
        assertThat(offset()).as("after the second Undo").isEqualTo(placed);
    }

    @Test
    void testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected() {
        loadFixture(HAND_PLACED_ANNOTATION);
        var placed = offset();
        var original = annotation().getAnnotation().text();
        var target = selectDecoration(attachmentTarget(ANNOTATED_NOTE, AttachmentKind.ANNOTATION));

        robot.click(screenPointOf(target), LEFT_BUTTON, DOUBLE_CLICK);
        var dialog = awaitDialog(AnnotationDialog.class);
        var text = selectLongestText(dialog);
        assertThat(text).as("the dialog offers a text other than the fixture's").isNotEqualTo(original);
        pressButton(dialog, modifyLabel());
        performLayout(LINE);

        assertThat(annotation().getAnnotation().text()).as("the annotation holds the new text").isEqualTo(text);
        assertThat(offset()).as("the annotation keeps its offset").isEqualTo(placed);
        assertThat(selectedTarget()).as("the annotation stays selected").isEqualTo(target);
    }

    private double offset() {
        return annotation().getUserYOffsetSs();
    }

    private AnnotationAttachment annotation() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> Objects.requireNonNull(
            song().getLine(LINE).getElement(ANNOTATED_NOTE).findAttachment(AttachmentKind.ANNOTATION))));
    }
}
