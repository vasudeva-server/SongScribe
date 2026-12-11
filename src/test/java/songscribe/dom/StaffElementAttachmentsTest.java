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
 * Removing by kind leaves the element's other kinds alone, and restoring an element from a
 * snapshot that holds none of a kind removes that kind, which is how an undo takes away an
 * attachment that an edit added.
 *
 * <p>Every concrete attachment class is a row, so a new class fails
 * {@link #testCasesCoverEveryAttachmentClass} rather than going untested.
 */
class StaffElementAttachmentsTest extends UnitTest {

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
        var otherKinds = AttachmentCase.cases()
            .<AttachmentKind<?>>map(each -> each.builder().get().kind())
            .filter(each -> each != kind)
            .distinct()
            .toList();

        element.removeAttachment(kind);
        element.removeAttachment(kind);

        assertThat(element.findAttachment(kind)).isNull();
        assertThat(element.getAttachments().stream().<AttachmentKind<?>>map(Attachment::kind))
            .containsExactlyInAnyOrderElementsOf(otherKinds);
    }

    @Test
    void testCasesCoverEveryAttachmentClass() {
        assertThat(AttachmentCase.cases().<Class<?>>map(AttachmentCase::attachmentClass))
            .containsExactlyInAnyOrderElementsOf(AttachmentCase.concreteAttachmentClasses());
    }
}
