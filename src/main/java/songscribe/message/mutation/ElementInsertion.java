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

import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Mutation recording an element insertion at an index on a line.
 *
 * @param element the inserted element itself and not a copy: undo removes it and redo puts the
 *     same instance back, so the spans and ties anchored on it stay valid
 */
public record ElementInsertion(Line line, int index, StaffElement element)
    implements LineScopedMutation {

    @Override
    public List<Mutation> inverse() {
        return List.of(new ElementDeletion(line, index, List.of(element)));
    }
}
