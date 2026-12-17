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
package songscribe.io.musicxml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWithBar;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * How an annotation's two placements — where the text sits against its note, and whether it sits
 * above the staff or below it — survive a write and a read.
 *
 * <p>Each is a write switch and a read switch that must agree, and the compiler cannot check that
 * they do. Both cases come from the enum itself, so a constant added to either one reaches these
 * tests without an edit here.
 *
 * <p>Where the annotation sits is here too, and it is not on the annotation: a hand-placed
 * vertical offset belongs to the attachment, so the writer takes it from there and the reader has
 * to put it back there. Nothing in either type makes those two agree.
 *
 * <p>A file states an annotation in front of the element that has it, so an annotation on a bar must
 * come back on the bar and not on the note beside it.
 *
 * <p>There is no case for a {@code <words>} that carries no {@code halign}. The writer sets the
 * attribute on every annotation it writes, and a document SongScribe did not write is refused
 * before any mapping runs, so no reader can meet one.
 */
class MusicXmlAnnotationTest extends UnitTest {

    private static final String ANNOTATION_TEXT = "dolce";

    /**
     * A hand-placed offset that is a fraction of a staff space, so the case fails if either side
     * of the {@code relative-y} conversion rounds it.
     */
    private static final double USER_Y_OFFSET_SS = 3.25;

    @ParameterizedTest
    @EnumSource(Annotation.Alignment.class)
    void testAnAnnotationKeepsItsAlignmentThroughAWriteAndARead(Annotation.Alignment alignment) throws Exception {
        var annotation = Annotation.of(ANNOTATION_TEXT, alignment, Annotation.DEFAULT_PLACEMENT);

        var restored = annotationOf(roundTrip(songWith(annotation)));

        assertThat(restored.text()).isEqualTo(ANNOTATION_TEXT);
        assertThat(restored.alignment()).isEqualTo(alignment);
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testAnAnnotationKeepsItsPlacementThroughAWriteAndARead(Direction placement) throws Exception {
        var annotation = Annotation.of(ANNOTATION_TEXT, Annotation.DEFAULT_ALIGNMENT, placement);

        assertThat(annotationOf(roundTrip(songWith(annotation))).placement()).isEqualTo(placement);
    }

    @Test
    void testAMultiLineBelowStaffAnnotationKeepsItsLinesThroughAWriteAndARead() throws Exception {
        var annotation = Annotation.of(
            "dolce\nmolto espressivo\nsempre", Annotation.DEFAULT_ALIGNMENT, Direction.DOWN);

        assertThat(annotationOf(roundTrip(songWith(annotation))).lines())
            .isEqualTo(annotation.lines());
    }

    @Test
    void testAHandPlacedVerticalOffsetSurvivesAWriteAndARead() throws Exception {
        var song = songWith(Annotation.of(ANNOTATION_TEXT), USER_Y_OFFSET_SS);

        assertThat(attachmentOf(roundTrip(song)).getUserYOffsetSs()).isEqualTo(USER_Y_OFFSET_SS);
    }

    @ParameterizedTest
    @MethodSource("songscribe.dom.StaffElementFactory#barTypes")
    void testAnAnnotationOnABarIsReadBackOnThatBarAloneWithItsOffset(ElementType barType) throws Exception {
        var bar = bar(barType);
        bar.putAttachment(attachmentWith(Annotation.of(ANNOTATION_TEXT), USER_Y_OFFSET_SS));

        var annotated = roundTrip(songOfLines(lineWithBar(bar))).getLine(0).getElements().stream()
            .filter(element -> element.findAttachment(AttachmentKind.ANNOTATION) != null)
            .toList();

        assertThat(annotated).extracting(StaffElement::getType).containsExactly(barType);

        var restored = attachmentOf(annotated.getFirst());

        assertThat(restored.getAnnotation().text()).isEqualTo(ANNOTATION_TEXT);
        assertThat(restored.getUserYOffsetSs()).isEqualTo(USER_Y_OFFSET_SS);
    }

    /** A one-line song whose only note carries {@code annotation}, at no offset. */
    private static Song songWith(Annotation annotation) {
        return songWith(annotation, 0);
    }

    /**
     * @param annotation    the annotation the song's only note carries
     * @param userYOffsetSs where its attachment sits, in staff spaces
     * @return a one-line song whose only note carries that annotation there
     */
    private static Song songWith(Annotation annotation, double userYOffsetSs) {
        return buildSong(line -> {
            var note = crotchet();
            line.append(note);
            note.putAttachment(attachmentWith(annotation, userYOffsetSs));
        });
    }

    private static AnnotationAttachment attachmentWith(Annotation annotation, double userYOffsetSs) {
        var attachment = new AnnotationAttachment(annotation);
        attachment.setUserOffset(UserOffset.vertical(userYOffsetSs));

        return attachment;
    }

    /**
     * @param song a song built by {@link #songWith}, or one read back from such a song
     * @return the annotation attachment on that song's only note
     */
    private static AnnotationAttachment attachmentOf(Song song) {
        return attachmentOf(song.getLine(0).getElement(0));
    }

    private static AnnotationAttachment attachmentOf(StaffElement element) {
        var attachment = element.findAttachment(AttachmentKind.ANNOTATION);
        assertThat(attachment).isNotNull();

        return attachment;
    }

    /**
     * @param song a song built by {@link #songWith}, or one read back from such a song
     * @return the annotation on that song's only note
     */
    private static Annotation annotationOf(Song song) {
        return attachmentOf(song).getAnnotation();
    }
}
