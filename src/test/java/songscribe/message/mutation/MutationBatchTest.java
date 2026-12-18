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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * What a {@link MutationBatch} answers about the lines that a real edit's mutations touch and
 * delete: a changed line is touched and not deleted, a deleted line is deleted and not touched.
 */
class MutationBatchTest extends UnitTest {

    private static final int QUAVERS = 4;
    private static final int CHANGED_LINE = 0;
    private static final int DELETED_LINE = 1;
    private static final int CHANGED_ELEMENT = 0;

    @Test
    void testAnEditThatChangesOneLineAndDeletesAnotherTouchesTheFirstAndDeletesTheSecond() {
        var song = lineOfQuavers(QUAVERS).getSong();
        song.insertEmptyLine(DELETED_LINE);
        var changed = song.getLine(CHANGED_LINE);
        var deleted = song.getLine(DELETED_LINE);

        try (var undo = new SongUndo()) {
            song.withModification(() -> {
                changed.setElement(CHANGED_ELEMENT, quaver());
                song.deleteLine(DELETED_LINE);
            });

            var batch = undo.edits().getFirst().getBatch();

            assertThat(batch.linesTouched()).containsExactly(changed);
            assertThat(batch.touchesLine(changed)).isTrue();
            assertThat(batch.touchesLine(deleted)).isFalse();
            assertThat(batch.deletes(deleted)).isTrue();
            assertThat(batch.deletes(changed)).isFalse();
            assertThat(batch.hasMutationOf(ElementReplacement.class)).isTrue();
            assertThat(batch.hasMutationOf(TempoChange.class)).isFalse();
        }
    }
}
