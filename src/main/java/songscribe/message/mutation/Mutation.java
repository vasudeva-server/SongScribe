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

/**
 * One recorded change to a song. Undo replays a batch in reverse, so the order in which records
 * are emitted is part of their meaning.
 *
 * <p>A record that removes state depending on an element is emitted before the change that
 * prompted it, so undo restores the element first and the dependent state finds what it points
 * at. The removals the modification rules make at the close of an edit are the exception, and
 * are emitted after the changes that broke them, because each judged the final state. A record
 * for terminal maintenance of another line is emitted after the line insertion or deletion that
 * prompted it, so undo handles it before the line operation.
 */
public sealed interface Mutation
    permits LineScopedMutation, LineInsertion, LineDeletion, DocumentMutation {

    /**
     * The records whose replay takes back this one. Undo has no replay of its own: it replays
     * these, so a record that names no inverse cannot be undone, and a new record does not compile
     * until it names one.
     *
     * @invariant replaying the result, in list order, after this record takes the song back to its
     *     state before this record
     * @invariant the inverse of each element of the result takes back that element
     */
    List<Mutation> inverse();
}
