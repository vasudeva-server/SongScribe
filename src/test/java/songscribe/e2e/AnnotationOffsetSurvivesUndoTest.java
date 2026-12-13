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
import static songscribe.e2e.AttachmentDialogDriver.ANNOTATED_NOTE;
import static songscribe.e2e.AttachmentDialogDriver.HAND_PLACED_ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;
import static songscribe.e2e.AttachmentDialogDriver.selectLongestText;

/**
 * An annotation that a document placed by hand keeps its user y offset when the note it sits on is
 * edited and the edit is undone and redone, and when its text is changed in the annotation dialog,
 * rather than taking the position the layout computes. That the offset survives a save and a load
 * is unit-tested in {@code MusicXmlAnnotationTest}.
 */
class AnnotationOffsetSurvivesUndoTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(app, score);

    @Test
    void testAHandPlacedOffsetSurvivesAnEditUndoRedoAndUndo() {
        score.loadFixture(HAND_PLACED_ANNOTATION);

        var placed = offset();
        assertThat(placed).as("the fixture places the annotation by hand").isNotZero();

        score.selectNote(ScoreDriver.FIRST_LINE, ANNOTATED_NOTE);
        app.clickAction(Actions.FLIP_STEM_DIRECTION_ACTION);
        score.performLayout(ScoreDriver.FIRST_LINE);
        assertThat(UndoDriver.canUndo()).as("the stem flip edits the annotated note").isTrue();
        assertThat(offset()).as("after the edit").isEqualTo(placed);

        undo.undo();
        assertThat(UndoDriver.canUndo()).as("Undo takes the edit back").isFalse();
        assertThat(offset()).as("after Undo").isEqualTo(placed);

        undo.redo();
        assertThat(offset()).as("after Redo").isEqualTo(placed);

        undo.undo();
        assertThat(offset()).as("after the second Undo").isEqualTo(placed);
    }

    @Test
    void testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected() {
        score.loadFixture(HAND_PLACED_ANNOTATION);
        var placed = offset();
        var original = annotation().getAnnotation().text();
        var target = hitRegions.selectDecoration(hitRegions.attachmentTarget(ANNOTATED_NOTE, AttachmentKind.ANNOTATION));

        app.robot().click(hitRegions.screenPointOf(target), LEFT_BUTTON, AppDriver.DOUBLE_CLICK);
        var dialog = dialogs.awaitDialog(AnnotationDialog.class);
        var text = selectLongestText(dialog);
        assertThat(text).as("the dialog offers a text other than the fixture's").isNotEqualTo(original);
        dialogs.pressButton(dialog, modifyLabel());
        score.performLayout(ScoreDriver.FIRST_LINE);

        assertThat(annotation().getAnnotation().text()).as("the annotation holds the new text").isEqualTo(text);
        assertThat(offset()).as("the annotation keeps its offset").isEqualTo(placed);
        assertThat(hitRegions.selectedTarget()).as("the annotation stays selected").isEqualTo(target);
    }

    private double offset() {
        return annotation().getUserYOffsetSs();
    }

    private AnnotationAttachment annotation() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> Objects.requireNonNull(
            score.song().getLine(ScoreDriver.FIRST_LINE).getElement(ANNOTATED_NOTE).findAttachment(AttachmentKind.ANNOTATION))));
    }
}
