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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link Song#insertEmptyLine} at the end of a song moves the song's terminal to the new line, with
 * its type, its annotation and the hand-placed offsets of the annotation.
 */
class TerminalMoveTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final double USER_X_OFFSET_SS = 1.5;
    private static final double USER_Y_OFFSET_SS = 3.25;

    @ParameterizedTest
    @EnumSource(TerminalType.class)
    void testALineAddedAtTheEndTakesTheTerminalWithItsAnnotationAndOneUndoRestoresTheSong(
        TerminalType terminalType
    ) {
        var annotation = Annotation.of("Fine");
        var attachment = new AnnotationAttachment(annotation);
        attachment.setUserXOffsetSs(USER_X_OFFSET_SS);
        attachment.setUserYOffsetSs(USER_Y_OFFSET_SS);

        var terminal = bar(terminalType.elementType());
        terminal.putAttachment(attachment);

        var song = songOfLines(List.of(crotchet(), terminal));
        var before = SongReading.of(song);
        var recorder = new BatchRecorder();

        try {
            var newLine = song.insertEmptyLine(song.lineCount());

            assertThat(song.getLine(FIRST_LINE).getElements()).extracting(StaffElement::getType)
                .containsExactly(ElementType.CROTCHET);
            assertThat(newLine.getElements()).extracting(StaffElement::getType)
                .containsExactly(terminalType.elementType());

            var moved = newLine.getElement(0).findAttachment(AttachmentKind.ANNOTATION);

            assertThat(moved).isNotNull();
            assertThat(moved.getAnnotation()).isEqualTo(annotation);
            assertThat(moved.getUserXOffsetSs()).isEqualTo(USER_X_OFFSET_SS);
            assertThat(moved.getUserYOffsetSs()).isEqualTo(USER_Y_OFFSET_SS);
            assertThat(recorder.edits()).hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(SongReading.of(song)).isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }
}
