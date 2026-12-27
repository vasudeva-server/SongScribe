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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Removing by kind leaves the element's other kinds alone, and restoring an element from a
 * snapshot that holds none of a kind removes that kind, which is how an undo takes away an
 * attachment that an edit added. A type holds the kinds that a file can keep on it, and a
 * conversion to the type keeps those. An attachment that replaces one of its kind takes the held
 * one's hand-placed offset, except that an annotation put on the other side of the staff keeps its
 * own.
 *
 * <p>Every concrete attachment class is a row, so a new class fails
 * {@link #testCasesCoverEveryAttachmentClass} rather than going untested.
 */
class StaffElementAttachmentsTest extends UnitTest {

    private static final UserOffset HELD_OFFSET = new UserOffset(new Ss(1.5), new Ss(-2.25));
    private static final UserOffset NEW_OFFSET = new UserOffset(new Ss(-0.5), new Ss(3.75));

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testAReplacingAttachmentTakesTheHandPlacedOffsetOfTheHeldOne(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        var held = testCase.builder().get();
        held.setUserOffset(HELD_OFFSET);
        element.putAttachment(held);
        var replacement = testCase.builder().get();

        element.putAttachment(replacement);

        assertThat(element.getAttachments()).singleElement().isSameAs(replacement);
        assertThat(replacement.getUserOffset()).isEqualTo(HELD_OFFSET);
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testAnAnnotationPutOnTheOtherSideOfTheStaffKeepsItsOwnOffset(Direction placement) {
        var element = lineOf(crotchet()).getElement(0);
        element.putAttachment(placedAnnotation(placement, HELD_OFFSET));
        var replacement = placedAnnotation(placement.opposite(), NEW_OFFSET);

        element.putAttachment(replacement);

        assertThat(element.getAttachments()).singleElement().isSameAs(replacement);
        assertThat(replacement.getUserOffset()).isEqualTo(NEW_OFFSET);
    }

    private static AnnotationAttachment placedAnnotation(Direction placement, UserOffset offset) {
        var attachment = new AnnotationAttachment(
            Annotation.of("dolce", Annotation.DEFAULT_ALIGNMENT, placement));
        attachment.setUserOffset(offset);

        return attachment;
    }

    @ParameterizedTest
    @EnumSource(ElementType.class)
    void testANoteOrRestHoldsEveryKindABarHoldsAnAnnotationOnlyAndAnyOtherTypeHoldsNone(ElementType type) {
        List<AttachmentKind<?>> expectedKinds;

        if (type.isNote() || type.isRest()) {
            expectedKinds = kinds().toList();
        } else if (type.isBar()) {
            expectedKinds = List.of(AttachmentKind.ANNOTATION);
        } else {
            expectedKinds = List.of();
        }

        assertThat(kinds().filter(type::canHold)).containsExactlyInAnyOrderElementsOf(expectedKinds);
    }

    /** Every kind, because the cases cover every attachment class. */
    private static Stream<AttachmentKind<?>> kinds() {
        return AttachmentCase.cases()
            .<AttachmentKind<?>>map(each -> each.builder().get().kind())
            .distinct();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testCopyingStateFromAnElementHoldingNoneOfTheKindRemovesIt(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        var attachment = testCase.builder().get();
        element.putAttachment(attachment);
        var kind = attachment.kind();
        var source = lineOf(crotchet()).getElement(0);

        element.copyStateFrom(source);

        assertThat(element.findAttachment(kind)).isNull();
        assertThat(element.getAttachments()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testRemovingAKindLeavesTheOtherKindsAndIsNotAnErrorWhenItIsAbsent(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        AttachmentCase.cases().forEach(each -> element.putAttachment(each.builder().get()));
        var kind = testCase.builder().get().kind();
        var otherKinds = kinds().filter(each -> each != kind).toList();

        element.removeAttachment(kind);
        element.removeAttachment(kind);

        assertThat(element.findAttachment(kind)).isNull();
        assertThat(element.getAttachments().stream().<AttachmentKind<?>>map(Attachment::kind))
            .containsExactlyInAnyOrderElementsOf(otherKinds);
    }

    /**
     * @param attachment the attachment the converted element carries
     * @param target     the type it is converted to
     */
    private record ConversionCase(AttachmentCase attachment, ElementType target) {

        @Override
        public String toString() {
            return attachment + " to " + target;
        }
    }

    static Stream<ConversionCase> conversionCases() {
        return AttachmentCase.cases().flatMap(attachment ->
            Stream.of(ElementType.values()).map(target -> new ConversionCase(attachment, target)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conversionCases")
    void testAConversionKeepsExactlyTheAttachmentsThatTheTargetTypeCanHold(ConversionCase testCase) {
        var source = lineOf(crotchet()).getElement(0);
        var attachment = testCase.attachment().builder().get();
        var kind = attachment.kind();
        source.putAttachment(attachment);

        var converted = StaffElement.convertedFrom(testCase.target(), source);

        var expectedKinds = testCase.target().canHold(kind)
            ? List.<AttachmentKind<?>>of(kind)
            : List.<AttachmentKind<?>>of();

        assertThat(converted.getAttachments().stream().<AttachmentKind<?>>map(Attachment::kind))
            .containsExactlyElementsOf(expectedKinds);
        assertThat(source.getAttachments()).as("the source is left untouched").containsExactly(attachment);
    }

    @Test
    void testCasesCoverEveryAttachmentClass() {
        assertThat(AttachmentCase.cases().<Class<?>>map(AttachmentCase::attachmentClass))
            .containsExactlyInAnyOrderElementsOf(AttachmentCase.concreteAttachmentClasses());
    }
}
