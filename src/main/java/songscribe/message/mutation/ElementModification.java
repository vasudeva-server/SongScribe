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
import java.util.Set;

import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Field changes on an existing element. {@link #beforeElement()} and {@link #afterElement()} are
 * clones of one element, taken around its writes, and are the source of truth for undo and redo;
 * replay restores them in place and preserves the identity of the element.
 *
 * <p>A final class and not a record, because a record's canonical constructor cannot be less
 * accessible than the record (JLS §8.10.4), and only {@link #from} may take the clones, which
 * makes them clones of one element by construction.
 */
public final class ElementModification implements LineScopedMutation {

    private final Line line;
    private final int index;
    private final Set<ElementField> fields;
    private final StaffElement beforeElement;
    private final StaffElement afterElement;

    private ElementModification(Line line, int index, Set<ElementField> fields,
                                StaffElement beforeElement, StaffElement afterElement) {
        this.line = line;
        this.index = index;
        this.fields = fields;
        this.beforeElement = beforeElement;
        this.afterElement = afterElement;
    }

    /**
     * Requires that {@code element} is the element at {@code index} on {@code line}, and that
     * {@code writes} is not empty. {@link #beforeElement()} is a clone of {@code element} as it is,
     * and {@link #afterElement()} a clone with {@code writes} applied; {@code element} itself is
     * untouched.
     */
    public static <E extends StaffElement> ElementModification from(Line line, int index, E element,
                                                                     List<? extends ElementWrite<? super E>> writes) {
        return new ElementModification(line, index, ElementWrite.fieldsOf(writes), element.clone(),
            ElementWrite.appliedAll(element, writes));
    }

    @Override
    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

    /**
     * @return every field the writes rewrite, as an unmodifiable set; the element changed nowhere
     *     else
     */
    public Set<ElementField> fields() {
        return fields;
    }

    public StaffElement beforeElement() {
        return beforeElement;
    }

    public StaffElement afterElement() {
        return afterElement;
    }

    @Override
    public List<Mutation> inverse() {
        return List.of(new ElementModification(line, index, fields, afterElement, beforeElement));
    }
}
