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

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link Song#replaceTerminal} turns the song's terminal into the other terminal type and keeps its
 * annotation; the terminal type that the song already ends with is not a replacement.
 */
class TerminalReplacementTest extends UnitTest {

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
        var annotation = Annotation.of("Fine");
        var terminal = bar(replacement.current().elementType());
        terminal.putAttachment(new AnnotationAttachment(annotation));

        var song = songOfLines(List.of(crotchet(), terminal));

        assertThat(song.canReplaceTerminal(replacement.incoming())).isTrue();
        assertThat(song.canReplaceTerminal(replacement.current())).isFalse();

        song.withModification(() -> song.replaceTerminal(replacement.incoming()));

        var elements = song.getLine(0).getElements();
        var replaced = elements.getLast();

        assertThat(replaced.getType()).isEqualTo(replacement.incoming().elementType());
        assertThat(replaced.findAttachment(AttachmentKind.ANNOTATION)).isNotNull();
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
}
