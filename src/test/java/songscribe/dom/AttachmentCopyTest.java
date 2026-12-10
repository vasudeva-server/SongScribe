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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * That copying an attachment carries everything the attachment holds — its payload, and the
 * hand-placed offsets that {@link Attachment} itself holds — and arrives as a separate attachment
 * of the same kind.
 *
 * <p>Copying is not a clipboard-only path. {@code StaffElement.copyStateFrom} rebuilds an
 * element's attachments by copying each one, and that is how undo and redo restore a note. So an
 * attachment kind that drops its payload or its offset here loses it the first time the notator
 * edits that note and presses Undo — with no warning, and with no way back, because the
 * snapshot the edit took had already lost it.
 *
 * <p>The rows are those of {@link AttachmentCase}, which {@link StaffElementAttachmentsTest}
 * asserts to be every concrete kind.
 */
class AttachmentCopyTest extends UnitTest {

    private static final double USER_X_OFFSET_SS = 1.5;
    private static final double USER_Y_OFFSET_SS = -2.25;

    static Stream<AttachmentCase> casesWithAPayload() {
        return AttachmentCase.cases().filter(testCase -> testCase.payload() != null);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.AttachmentCase#cases")
    void testACopyIsASeparateAttachmentOfTheSameKindWithTheOriginalsOffsets(AttachmentCase testCase) {
        var original = testCase.builder().get();
        original.setUserXOffsetSs(USER_X_OFFSET_SS);
        original.setUserYOffsetSs(USER_Y_OFFSET_SS);

        var copy = original.copy();

        assertThat(copy).isNotSameAs(original).isInstanceOf(testCase.attachmentClass());
        assertThat(copy.getUserXOffsetSs()).isEqualTo(USER_X_OFFSET_SS);
        assertThat(copy.getUserYOffsetSs()).isEqualTo(USER_Y_OFFSET_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casesWithAPayload")
    void testACopyKeepsThePayloadOfTheOriginal(AttachmentCase testCase) {
        var payload = testCase.payload();
        assertThat(payload).isNotNull();
        var original = testCase.builder().get();

        assertThat(payload.apply(original.copy())).isEqualTo(payload.apply(original));
    }
}
