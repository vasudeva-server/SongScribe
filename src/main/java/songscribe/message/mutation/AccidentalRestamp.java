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

import songscribe.dom.AccidentalState;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;

/**
 * The chain walk's own restamp of one note's accidental state, and the only record of one. A
 * notator's accidental edit is an {@link ElementModification}, so a restamp never starts a second
 * walk.
 *
 * <p>A restamp changes what is written on {@code note}, never what it sounds. Recording one
 * therefore runs no span sweep and no key maintenance: no span outcome and no inherited key reads
 * the accidental state. Replay writes the saved state on {@code note} itself, with no clone and no
 * index, so the identity of the note, and every other record that holds it, stays valid.
 *
 * @param line {@code note}'s line
 * @param before {@code note}'s state before the walk stamped it
 * @param after {@code note}'s state as the walk stamped it
 */
public record AccidentalRestamp(Line line, NoteElement note, AccidentalState before, AccidentalState after)
    implements LineScopedMutation {

    @Override
    public List<Mutation> inverse() {
        return List.of(new AccidentalRestamp(line, note, after, before));
    }
}
