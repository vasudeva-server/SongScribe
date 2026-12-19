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
import static songscribe.dom.AnnotatedTerminals.annotatedTerminal;
import static songscribe.dom.AnnotatedTerminals.assertKeepsTheAnnotation;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link Song#insertEmptyLine} at the end of a song moves the song's terminal to the new line, with
 * its type, its annotation and the hand-placed offsets of the annotation.
 */
class TerminalMoveTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    @ParameterizedTest
    @EnumSource(TerminalType.class)
    void testALineAddedAtTheEndTakesTheTerminalWithItsAnnotationAndOneUndoRestoresTheSong(
        TerminalType terminalType
    ) {
        var song = songOfLines(List.of(crotchet(), annotatedTerminal(terminalType)));
        var before = SongReading.from(song);
        var recorder = new BatchRecorder(song);

        try {
            var newLine = song.insertEmptyLine(song.lineCount());

            assertThat(song.getLine(FIRST_LINE).getElements()).extracting(StaffElement::getType)
                .containsExactly(ElementType.CROTCHET);
            assertThat(newLine.getElements()).extracting(StaffElement::getType)
                .containsExactly(terminalType.elementType());

            assertKeepsTheAnnotation(newLine.getElement(0));
            assertThat(recorder.edits()).hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }
}
