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

import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * After an edit, a selected fermata, annotation or articulation stays selected when the notation
 * it names still exists, and is deselected when it no longer does. An undo or a redo restores a
 * note by copying state onto it, which replaces its attachments and articulations with copies, so
 * the selection has to follow the place the decoration holds rather than the decoration object.
 *
 * <p>The edit that spans lines is the redo of the deletion of a whole line. The score has no
 * gesture that drags a decoration, so the undo of an edit to the note stands in for the undo of a
 * drag: both restore the note's attachments through the same copy.
 */
class DecorationSelectionRevalidationTest extends AttachmentDialogE2ETest {

    /**
     * One edit made while a decoration is selected.
     *
     * @param description   names the parameterized case
     * @param arrange       builds the song and selects the decoration, and answers its target
     * @param edit          the edit made while the decoration is selected
     * @param selectedAfter whether the target is selected after the edit
     */
    private record RevalidationCase(
        String description,
        Function<DecorationSelectionRevalidationTest, HitTarget.Selectable> arrange,
        Consumer<DecorationSelectionRevalidationTest> edit,
        boolean selectedAfter
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RevalidationCase> revalidationCases() {
        return Stream.of(
            new RevalidationCase(
                "undo of the edit that added a fermata",
                DecorationSelectionRevalidationTest::selectAFermataAddedByTheLastEdit,
                DecorationSelectionRevalidationTest::undo,
                false),
            new RevalidationCase(
                "redo of the deletion of the line that holds an annotation",
                DecorationSelectionRevalidationTest::selectAnAnnotationOfARestoredLine,
                DecorationSelectionRevalidationTest::redo,
                false),
            new RevalidationCase(
                "undo of an edit of the note that holds an annotation",
                DecorationSelectionRevalidationTest::selectAnAnnotationAfterAnEditOfItsNote,
                DecorationSelectionRevalidationTest::undo,
                true),
            new RevalidationCase(
                "undo of an edit of the note that holds an articulation",
                DecorationSelectionRevalidationTest::selectAnArticulationAfterAnEditOfItsNote,
                DecorationSelectionRevalidationTest::undo,
                true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("revalidationCases")
    void testAnEditKeepsASelectedDecorationOnlyWhileItsNotationExists(RevalidationCase testCase) {
        var target = testCase.arrange().apply(this);
        assertThat(selectedTarget()).as("the arrangement selects the decoration").isEqualTo(target);

        testCase.edit().accept(this);

        if (testCase.selectedAfter()) {
            assertThat(selectedTarget()).as("the decoration stays selected").isEqualTo(target);
        } else {
            assertThat(selectedTarget()).as("no target is selected").isNull();
        }
    }

    private HitTarget.Selectable selectAFermataAddedByTheLastEdit() {
        buildANoteWith(Actions.FERMATA_ACTION);

        return selectDecoration(attachmentTarget(DECORATED_NOTE, AttachmentKind.FERMATA));
    }

    private HitTarget.Selectable selectAnAnnotationAfterAnEditOfItsNote() {
        loadFixture(HAND_PLACED_ANNOTATION);
        selectNote(LINE, ANNOTATED_NOTE);
        clickAction(Actions.FLIP_STEM_DIRECTION_ACTION);

        return selectDecoration(attachmentTarget(ANNOTATED_NOTE, AttachmentKind.ANNOTATION));
    }

    private HitTarget.Selectable selectAnArticulationAfterAnEditOfItsNote() {
        buildANoteWith(Actions.ACCENT_ACTION);
        clickAction(Actions.FLIP_STEM_DIRECTION_ACTION);

        return selectDecoration(articulationTarget(DECORATED_NOTE, ArticulationType.ACCENT));
    }

    private HitTarget.Selectable selectAnAnnotationOfARestoredLine() {
        loadFixture(HAND_PLACED_ANNOTATION);
        addLineAtEnd();
        performLayout(LINE);
        enterSelectMode();
        clickAt(staffHeaderPoint(LINE));
        pressKey(KeyEvent.VK_DELETE, 0);
        undo();
        performLayout(LINE);

        return selectDecoration(attachmentTarget(ANNOTATED_NOTE, AttachmentKind.ANNOTATION));
    }

    private void undo() {
        clickAction(Actions.UNDO_ACTION);
        performLayout(LINE);
    }

    private void redo() {
        clickAction(Actions.REDO_ACTION);
        performLayout(LINE);
    }
}
