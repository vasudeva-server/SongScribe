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

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * Mutation recording the deletion of a contiguous range of elements from a line; a single
 * element is a range of one.
 *
 * @param begin the index the first removed element had
 * @param deletedElements the removed elements, in order, starting at {@code begin}; not empty
 */
public record ElementDeletion(Line line, int begin, List<StaffElement> deletedElements)
    implements LineScopedMutation {

    public ElementDeletion {
        deletedElements = List.copyOf(deletedElements);
    }

    /**
     * @return the indices the removed elements had, derived from {@link #begin()} and
     *     {@link #deletedElements()}
     */
    public ElementRange range() {
        return new ElementRange(begin, begin + deletedElements.size() - 1);
    }

    @Override
    public List<Mutation> inverse() {
        var insertions = new ArrayList<Mutation>(deletedElements.size());

        for (var i = 0; i < deletedElements.size(); i++) {
            insertions.add(new ElementInsertion(line, begin + i, deletedElements.get(i)));
        }

        return List.copyOf(insertions);
    }
}
