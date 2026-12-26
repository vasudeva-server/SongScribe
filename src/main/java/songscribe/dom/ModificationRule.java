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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineScopedMutation;
import songscribe.message.mutation.Mutation;

/**
 * A domain rule judged once for each edit, over the whole of what the edit did, rather than
 * after each mutation.
 */
interface ModificationRule {

    /**
     * Each removal it makes that loses information is reported to the user through
     * {@link Song#report}.
     *
     * @param batch never empty
     */
    void apply(Song song, List<Mutation> batch);

    /**
     * The lines that {@code batch} touched: the line of each line-scoped mutation and of each
     * line insertion, while that line is in {@code song}.
     *
     * @return the lines in the order the batch first touched them
     */
    static Set<Line> touchedLines(Song song, List<Mutation> batch) {
        var touched = new LinkedHashSet<Line>();

        for (var mutation : batch) {
            var line = switch (mutation) {
                case LineScopedMutation scoped -> scoped.line();
                case LineInsertion insertion -> insertion.line();
                case LineDeletion _, DocumentMutation _ -> null;
            };

            if (line != null && song.indexOfLine(line) != null) {
                touched.add(line);
            }
        }

        return touched;
    }
}
