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

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;

/**
 * Every change that one edit, undo or redo made to a song, in the order it made them. A batch is
 * never empty and never changes.
 */
public final class MutationBatch {

    private final List<Mutation> mutations;

    private MutationBatch(List<Mutation> mutations) {
        this.mutations = mutations;
    }

    /** @return {@code null} when {@code mutations} is empty */
    public static @Nullable MutationBatch of(List<Mutation> mutations) {
        return mutations.isEmpty() ? null : new MutationBatch(List.copyOf(mutations));
    }

    public List<Mutation> list() {
        return mutations;
    }

    public Mutation first() {
        return mutations.getFirst();
    }

    /**
     * @return the lines that the line-scoped mutations change, compared by identity. A line that a
     *     mutation inserts or deletes is not among them; {@link #deletes} answers for a deletion.
     */
    public Set<Line> linesTouched() {
        var touched = Collections.<Line>newSetFromMap(new IdentityHashMap<>());

        for (var mutation : mutations) {
            if (mutation instanceof LineScopedMutation lineMutation) {
                touched.add(lineMutation.line());
            }
        }

        return touched;
    }

    public boolean touchesLine(Line line) {
        return linesTouched().contains(line);
    }

    public boolean deletes(Line line) {
        for (var mutation : mutations) {
            if (mutation instanceof LineDeletion deletion && deletion.deletedLine() == line) {
                return true;
            }
        }

        return false;
    }

    public boolean hasMutationOf(Class<? extends Mutation> type) {
        for (var mutation : mutations) {
            if (type.isInstance(mutation)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public String toString() {
        return mutations.toString();
    }
}
