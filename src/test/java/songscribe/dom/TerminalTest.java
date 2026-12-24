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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.AnnotatedTerminals.annotatedTerminal;
import static songscribe.dom.AnnotatedTerminals.assertKeepsTheAnnotation;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link Song#replaceTerminal} turns the song's terminal into the other terminal type and keeps its
 * annotation; the terminal type that the song already ends with is not a replacement.
 * {@link Song#insertEmptyLine} at the end of a song moves the song's terminal to the new line, with
 * its type, its annotation and the hand-placed offsets of the annotation.
 */
class TerminalTest extends UnitTest {

    private record Replacement(TerminalType current, TerminalType incoming) {}

    static Stream<Replacement> replacements() {
        return Stream.of(TerminalType.values())
            .flatMap(current -> Stream.of(TerminalType.values())
                .filter(incoming -> incoming != current)
                .map(incoming -> new Replacement(current, incoming)));
    }

    @ParameterizedTest
    @MethodSource("replacements")
    void testTheTerminalBecomesTheIncomingTypeAndKeepsItsAnnotation(Replacement replacement) {
        var terminal = annotatedTerminal(replacement.current());
        var song = songOfLines(List.of(crotchet(), terminal));

        assertThat(song.canReplaceTerminal(replacement.incoming())).isTrue();
        assertThat(song.canReplaceTerminal(replacement.current())).isFalse();

        song.withModification(() -> song.replaceTerminal(replacement.incoming()));

        var elements = song.getLine(0).getElements();
        var replaced = elements.getLast();

        assertThat(replaced.getType()).isEqualTo(replacement.incoming().elementType());
        assertKeepsTheAnnotation(replaced);
        assertThat(elements).hasSize(2);
    }

    @ParameterizedTest
    @EnumSource(TerminalType.class)
    void testReplacingTheTerminalWithItsOwnTypeChangesNothing(TerminalType current) {
        var song = songOfLines(List.of(crotchet(), bar(current.elementType())));
        var terminal = song.getLine(0).getElements().getLast();

        song.withModification(() -> song.replaceTerminal(current));

        assertThat(song.getLine(0).getElements().getLast()).isSameAs(terminal);
    }

    @ParameterizedTest
    @EnumSource(TerminalType.class)
    void testALineAddedAtTheEndTakesTheTerminalWithItsAnnotationAndOneUndoRestoresTheSong(
        TerminalType terminalType
    ) {
        var song = songOfLines(List.of(crotchet(), annotatedTerminal(terminalType)));
        var before = SongReading.from(song);
        BatchRecorder.whileRecording(song, recorder -> {
            var newLine = song.insertEmptyLine(song.lineCount());

            assertThat(song.getLine(0).getElements()).extracting(StaffElement::getType)
                .containsExactly(ElementType.CROTCHET);
            assertThat(newLine.getElements()).extracting(StaffElement::getType)
                .containsExactly(terminalType.elementType());

            assertKeepsTheAnnotation(newLine.getElement(0));
            assertThat(recorder.edits()).hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).isEqualTo(before);
        });
    }
}
