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
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An annotation that a document placed by hand keeps its user y offset when the note it sits on is
 * edited and the edit is undone and redone, rather than taking the position the layout computes.
 * That the offset survives a save and a load is unit-tested in {@code MusicXmlAnnotationTest}.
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

    private double offset() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var attachment = song().getLine(LINE).getElement(ANNOTATED_NOTE).findAttachment(AnnotationAttachment.class);

            return Objects.requireNonNull(attachment).getUserYOffsetSs();
        }));
    }
}
