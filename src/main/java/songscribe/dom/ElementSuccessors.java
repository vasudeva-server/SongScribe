/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.Mutation;

/**
 * Which element an edit put in the place of which, so that a rule can tell an element that became
 * another one, as a crotchet becomes a quaver, from one that is gone.
 */
final class ElementSuccessors {

    private final Map<StaffElement, StaffElement> successors = new IdentityHashMap<>();

    static ElementSuccessors none() {
        return new ElementSuccessors();
    }

    static ElementSuccessors of(Collection<? extends Mutation> edit) {
        var successors = new ElementSuccessors();

        for (var mutation : edit) {
            if (mutation instanceof ElementReplacement replacement) {
                successors.add(replacement.oldElement(), replacement.newElement());
            }
        }

        return successors;
    }

    ElementSuccessors copy() {
        var copy = new ElementSuccessors();
        copy.successors.putAll(successors);

        return copy;
    }

    void add(StaffElement old, StaffElement successor) {
        if (old != successor) {
            successors.put(old, successor);
        }

        // An element that comes back stands for itself again, so that no chain of successors is a ring.
        successors.remove(successor);
    }

    /**
     * @param element an element that was in the song when the edit began
     * @return what stands in its place now, {@code element} itself when the edit did not replace it;
     *     it can be in no line, when the edit deleted it
     */
    StaffElement latest(StaffElement element) {
        var latest = element;

        for (@Nullable StaffElement next = element; next != null; next = successors.get(next)) {
            latest = next;
        }

        return latest;
    }
}
