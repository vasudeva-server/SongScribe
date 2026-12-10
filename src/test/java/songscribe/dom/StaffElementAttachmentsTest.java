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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * An element holds one attachment per kind: a put over an attachment of the same kind keeps the
 * notator's hand-placed position, and restoring an element's state from a snapshot does too, which
 * is how an undo puts back the attachment that an edit replaced.
 *
 * <p>Removing by kind leaves the element's other kinds alone, and restoring an element from a
 * snapshot that holds none of a kind removes that kind, which is how an undo takes away an
 * attachment that an edit added.
 *
 * <p>Every concrete attachment class is a row, so a new kind fails
 * {@link #testCasesCoverEveryAttachmentKind} rather than going untested.
 */
class StaffElementAttachmentsTest extends UnitTest {

    private static final double REPLACED_X_OFFSET_SS = 1.5;
    private static final double REPLACED_Y_OFFSET_SS = -2.25;
    private static final double SOURCE_X_OFFSET_SS = -0.75;
    private static final double SOURCE_Y_OFFSET_SS = 3.5;

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testAPutOverAnAttachmentOfTheSameKindTakesItsOffsetsAndReplacesIt(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        var replaced = placedAttachmentOn(element, testCase, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS);
        var replacement = testCase.builder().get();

        element.putAttachment(replacement);

        assertThat(replacement.getUserXOffsetSs()).isEqualTo(REPLACED_X_OFFSET_SS);
        assertThat(replacement.getUserYOffsetSs()).isEqualTo(REPLACED_Y_OFFSET_SS);
        assertThat(element.getAttachments()).containsExactly(replacement).doesNotContain(replaced);
        assertThat(element.findAttachment(replacement.kind())).isSameAs(replacement);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testCopyingStateOntoAnElementHoldingTheKindLeavesTheSourcesOffsets(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        var source = lineOf(crotchet()).getElement(0);
        var kind = placedAttachmentOn(element, testCase, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS).kind();
        placedAttachmentOn(source, testCase, SOURCE_X_OFFSET_SS, SOURCE_Y_OFFSET_SS);

        element.copyStateFrom(source);

        var held = element.findAttachment(kind);
        assertThat(held).isNotNull();
        assertThat(held.getUserXOffsetSs()).isEqualTo(SOURCE_X_OFFSET_SS);
        assertThat(held.getUserYOffsetSs()).isEqualTo(SOURCE_Y_OFFSET_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testCopyingStateFromAnElementHoldingNoneOfTheKindRemovesIt(AttachmentCase testCase) {
        var element = lineOf(crotchet()).getElement(0);
        var kind = placedAttachmentOn(element, testCase, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS).kind();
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

        element.removeAttachment(kind);
        element.removeAttachment(kind);

        assertThat(element.findAttachment(kind)).isNull();
        assertThat(element.getAttachments())
            .hasSize(AttachmentCase.concreteAttachmentKinds().size() - 1)
            .noneMatch(attachment -> attachment.kind() == kind);
    }

    @Test
    void testCasesCoverEveryAttachmentKind() {
        assertThat(AttachmentCase.cases().<Class<?>>map(AttachmentCase::kind))
            .containsExactlyInAnyOrderElementsOf(AttachmentCase.concreteAttachmentKinds());
    }

    private static Attachment placedAttachmentOn(
            StaffElement element, AttachmentCase testCase, double xOffsetSs, double yOffsetSs) {
        var attachment = testCase.builder().get();
        element.putAttachment(attachment);
        attachment.setUserXOffsetSs(xOffsetSs);
        attachment.setUserYOffsetSs(yOffsetSs);

        return attachment;
    }
}
