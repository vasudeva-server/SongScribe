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

package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.loadSongOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link AttachmentLoadPass#run}, as {@link SongLoad#run} runs it: an attachment that its element
 * cannot hold is removed and reported under the heading of its class, and one that its element can
 * hold stays.
 *
 * <p>The attachments are those of {@link AttachmentCase}, which {@link StaffElementAttachmentsTest}
 * asserts to be every concrete class.
 */
class AttachmentLoadPassTest extends UnitTest {

    private static final int LINE = 0;

    /**
     * @param holder     the element that carries the attachment
     * @param attachment the attachment, new for each case
     */
    private record HolderCase(StaffElement holder, Attachment attachment) {

        @Override
        public String toString() {
            return attachment.getClass().getSimpleName() + " on " + holder.getType();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notHeldCases")
    void testAnAttachmentItsElementCannotHoldIsRemovedAndReportedUnderTheHeadingOfItsClass(HolderCase testCase)
        throws RefusedSongException {
        var loaded = loadBetweenNotes(testCase);
        var attachment = testCase.attachment();

        assertThat(testCase.holder().findAttachment(attachment.kind())).isNull();
        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            removalHeading(attachment), MarkDamage.WRONG_ELEMENT, new LineRange(LINE, LINE)));
    }

    /** A bar holds an annotation and no other attachment; a breath mark holds none. */
    static Stream<HolderCase> notHeldCases() {
        return Stream.concat(
            barCases().filter(testCase -> !(testCase.attachment() instanceof AnnotationAttachment)),
            attachments().map(attachment -> new HolderCase(breathMark(), attachment)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("heldCases")
    void testAnAttachmentItsElementCanHoldStaysAndIsNotReported(HolderCase testCase) throws RefusedSongException {
        var loaded = loadBetweenNotes(testCase);
        var attachment = testCase.attachment();

        assertThat(testCase.holder().findAttachment(attachment.kind())).isSameAs(attachment);
        assertThat(loaded.report().isEmpty()).isTrue();
    }

    static Stream<HolderCase> heldCases() {
        return barCases().filter(testCase -> testCase.attachment() instanceof AnnotationAttachment);
    }

    /** Every attachment on every bar that can stand between two notes, which a final double barline cannot. */
    private static Stream<HolderCase> barCases() {
        return barTypes()
            .filter(type -> type != ElementType.FINAL_DOUBLE_BARLINE)
            .flatMap(type -> attachments().map(attachment -> new HolderCase(bar(type), attachment)));
    }

    private static Stream<Attachment> attachments() {
        return AttachmentCase.cases().map(testCase -> testCase.builder().get());
    }

    private static ChangeHeading removalHeading(Attachment attachment) {
        return switch (attachment) {
            case AnnotationAttachment _ -> ChangeHeading.ANNOTATIONS_REMOVED;
            case BeatChangeAttachment _ -> ChangeHeading.BEAT_CHANGES_REMOVED;
            case TempoChangeAttachment _ -> ChangeHeading.TEMPO_CHANGES_REMOVED;
            case FermataAttachment _ -> ChangeHeading.FERMATAS_REMOVED;
            case DynamicAttachment _ -> ChangeHeading.DYNAMICS_REMOVED;
        };
    }

    /** Loads a song of one line: a note, the case's element with its attachment, and a note. */
    private static SongLoad.LoadedSong loadBetweenNotes(HolderCase testCase) throws RefusedSongException {
        var holder = testCase.holder();
        holder.putAttachment(testCase.attachment());

        return loadSongOfLines(List.of(List.of(crotchet(), holder, crotchet())));
    }
}
