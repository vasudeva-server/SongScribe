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

package songscribe.message.mutation;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfLines;

/**
 * Which lines a {@link MutationBatch} of a real edit answers as touched when the edit both changes
 * a line in place and inserts or deletes that same line.
 */
class MutationBatchTest extends UnitTest {

    private static final int QUAVERS = 4;
    private static final int FIRST_LINE = 0;
    private static final int MIDDLE_LINE = 1;

    /**
     * @param song the song to edit, built fresh for the case
     * @param edit the edit, which answers the line it inserts or deletes
     */
    private record StructuralEditCase(String description, Supplier<Song> song, Function<Song, Line> edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StructuralEditCase> structuralEditCases() {
        return Stream.of(
            new StructuralEditCase("a new first line takes the key of the line after it",
                () -> lineOfQuavers(QUAVERS).getSong(),
                song -> song.insertEmptyLine(FIRST_LINE)),
            new StructuralEditCase("a deleted line loses the start of a word that leaves it",
                () -> songOfLines(
                    List.of(syllable("a", SyllableEnd.WORD_END)),
                    List.of(syllable("b", SyllableEnd.CONTINUES)),
                    List.of(syllable("c", SyllableEnd.WORD_END))),
                song -> {
                    var deleted = song.getLine(MIDDLE_LINE);
                    song.deleteLine(MIDDLE_LINE);

                    return deleted;
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("structuralEditCases")
    void testALineChangedInPlaceIsTouchedEvenWhenTheBatchAlsoInsertsOrDeletesIt(StructuralEditCase testCase) {
        var song = testCase.song().get();

        try (var undo = new SongUndo(song, messageCenter)) {
            var line = testCase.edit().apply(song);
            var batch = undo.edits().getFirst().getBatch();

            assertThat(batch.mutations()).anyMatch(mutation ->
                mutation instanceof LineInsertion insertion && insertion.line() == line
                    || mutation instanceof LineDeletion deletion && deletion.deletedLine() == line);
            assertThat(batch.mutations()).anyMatch(mutation ->
                mutation instanceof LineScopedMutation lineMutation && lineMutation.line() == line);
            assertThat(batch.linesTouched()).contains(line);
        }
    }
}
