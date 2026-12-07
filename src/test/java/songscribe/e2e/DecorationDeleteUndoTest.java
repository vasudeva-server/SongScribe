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
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentCase;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.FermataAttachment;
import songscribe.dom.TempoChangeAttachment;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Delete removes a selected decoration from the element that holds it, and Undo puts back one
 * equal to it. Every kind of attachment is a row, and so is an articulation, so a new kind fails
 * {@link #testCasesCoverEveryAttachmentKindAndTheArticulation} rather than going untested.
 */
class DecorationDeleteUndoTest extends AttachmentDialogE2ETest {

    /**
     * One kind of decoration.
     *
     * @param description     names the parameterized case
     * @param decorationClass the class of the decoration the arrangement selects
     * @param arrange         builds the song and selects the decoration, and answers its target
     */
    private record DeleteCase(
        String description,
        Class<?> decorationClass,
        Function<DecorationDeleteUndoTest, HitTarget.Selectable> arrange
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DeleteCase> deleteCases() {
        return Stream.of(
            new DeleteCase(
                "fermata",
                FermataAttachment.class,
                test -> test.selectAttachmentOfANewNote(Actions.FERMATA_ACTION, AttachmentKind.FERMATA)),
            new DeleteCase(
                "dynamic",
                DynamicAttachment.class,
                test -> test.selectAttachmentOfANewNote(Actions.DYNAMIC_P_ACTION, AttachmentKind.DYNAMIC)),
            new DeleteCase(
                "annotation",
                AnnotationAttachment.class,
                test -> test.selectAttachmentOfAFixture(HAND_PLACED_ANNOTATION, ANNOTATED_NOTE, AttachmentKind.ANNOTATION)),
            new DeleteCase(
                "tempo change",
                TempoChangeAttachment.class,
                test -> test.selectAttachmentOfAFixture(LENIENT_TUPLETS, TEMPO_CHANGE_NOTE, AttachmentKind.TEMPO_CHANGE)),
            new DeleteCase(
                "beat change",
                BeatChangeAttachment.class,
                test -> test.selectAttachmentOfAFixture(LENIENT_TUPLETS, BEAT_CHANGE_NOTE, AttachmentKind.BEAT_CHANGE)),
            new DeleteCase(
                "articulation",
                Articulation.class,
                DecorationDeleteUndoTest::selectAnArticulationOfANewNote)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deleteCases")
    void testDeleteRemovesASelectedDecorationAndUndoPutsBackAnEqualOne(DeleteCase testCase) {
        var target = testCase.arrange().apply(this);
        assertThat(selectedTarget()).as("the arrangement selects the decoration").isEqualTo(target);
        var before = decorationOn(target);
        assertThat(before).as("the element holds the decoration").isInstanceOf(testCase.decorationClass());

        pressKey(KeyEvent.VK_DELETE, 0);
        performLayout(LINE);
        assertThat(decorationOn(target)).as("after Delete the element holds none").isNull();

        clickAction(Actions.UNDO_ACTION);
        performLayout(LINE);
        assertThat(decorationOn(target)).as("after Undo the element holds one equal to it")
            .usingRecursiveComparison()
            .withStrictTypeChecking()
            .isEqualTo(before);
    }

    @Test
    void testCasesCoverEveryAttachmentKindAndTheArticulation() {
        var decorationClasses = new ArrayList<Class<?>>(AttachmentCase.concreteAttachmentKinds());
        decorationClasses.add(Articulation.class);

        assertThat(deleteCases().map(DeleteCase::decorationClass)).containsExactlyInAnyOrderElementsOf(decorationClasses);
    }

    private HitTarget.Selectable selectAttachmentOfANewNote(UIAction decoration, AttachmentKind<?> kind) {
        buildANoteWith(decoration);

        return selectDecoration(attachmentTarget(DECORATED_NOTE, kind));
    }

    private HitTarget.Selectable selectAnArticulationOfANewNote() {
        buildANoteWith(Actions.ACCENT_ACTION);

        return selectDecoration(articulationTarget(DECORATED_NOTE, ArticulationType.ACCENT));
    }

    private HitTarget.Selectable selectAttachmentOfAFixture(String fixture, int elementIndex, AttachmentKind<?> kind) {
        loadFixture(fixture);

        return selectDecoration(attachmentTarget(elementIndex, kind));
    }

    /** The decoration that {@code target} names, or {@code null} when its element holds none. */
    private static @Nullable Object decorationOn(HitTarget.Selectable target) {
        return GuiActionRunner.execute(() -> switch (target) {
            case HitTarget.Attachment(var element, var kind) -> element.findAttachment(kind);
            case HitTarget.Articulation(var note, var type) -> note.findArticulation(type);
            default -> throw new AssertionError("not a decoration: " + target);
        });
    }
}
