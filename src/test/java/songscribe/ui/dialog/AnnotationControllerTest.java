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
package songscribe.ui.dialog;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.UserOffset;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * The contract of {@link AnnotationController}'s commit on the hand-placed offsets: a change that
 * keeps the placement keeps them, and a change of placement does not.
 */
class AnnotationControllerTest extends UnitTest {

    private static final UserOffset OFFSET = new UserOffset(new Ss(1.5), new Ss(-2.25));
    private static final String TEXT = "dolce";
    private static final String OTHER_TEXT = "cresc.";
    private static final String ONE_NOTE = "N";

    @ParameterizedTest(name = "{0}")
    @EnumSource(Direction.class)
    void testAChangeThatKeepsThePlacementKeepsTheOffsets(Direction placement) {
        var note = noteWithPlacedAnnotation(placement);

        commit(note, placement);

        var held = note.findAttachment(AttachmentKind.ANNOTATION);
        assertThat(held).isNotNull();
        assertThat(held.getAnnotation().text()).isEqualTo(OTHER_TEXT);
        assertThat(held.getUserOffset()).isEqualTo(OFFSET);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Direction.class)
    void testAChangeOfPlacementDropsTheOffsets(Direction placement) {
        var note = noteWithPlacedAnnotation(placement);

        commit(note, placement.opposite());

        var held = note.findAttachment(AttachmentKind.ANNOTATION);
        assertThat(held).isNotNull();
        assertThat(held.getAnnotation().placement()).isEqualTo(placement.opposite());
        assertThat(held.getUserOffset()).isEqualTo(UserOffset.NONE);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Direction.class)
    void testOneUndoOfAChangeOfPlacementRestoresTheAnnotationAndItsOffsets(Direction placement) {
        var song = compactSong(Key.NO_ACCIDENTALS, ONE_NOTE);
        var line = song.getLine(0);
        var note = line.getElement(0);
        song.edit(null, () -> line.write(note, new ElementWrite.PutAttachment(placedAnnotation(placement))));

        try (var undo = new SongUndo(song)) {
            commit(note, placement.opposite());
            undo.history().undo();

            var restored = note.findAttachment(AttachmentKind.ANNOTATION);
            assertThat(restored).isNotNull();
            assertThat(restored.getAnnotation().text()).isEqualTo(TEXT);
            assertThat(restored.getAnnotation().placement()).isEqualTo(placement);
            assertThat(restored.getUserOffset()).isEqualTo(OFFSET);
            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
        }
    }

    private static StaffElement noteWithPlacedAnnotation(Direction placement) {
        var note = crotchet();
        ElementWrite.writeDetached(note, new ElementWrite.PutAttachment(placedAnnotation(placement)));

        lineOf(note);

        return note;
    }

    private static AnnotationAttachment placedAnnotation(Direction placement) {
        var attachment = new AnnotationAttachment(
            Annotation.of(TEXT, Annotation.DEFAULT_ALIGNMENT, placement));
        attachment.setUserOffset(OFFSET);

        return attachment;
    }

    private static void commit(StaffElement note, Direction placement) {
        var values = Annotation.of(OTHER_TEXT, Annotation.DEFAULT_ALIGNMENT, placement);

        assertThat(new AnnotationController(note).ops().submit().apply(values))
            .as("the outcome of the OK")
            .isEqualTo(AfterCommit.CLOSE);
    }
}
