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

import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Field changes on an existing element. {@link #beforeElement()} and {@link #afterElement()} are
 * clones of one element, taken around its writes, and are the source of truth for undo and redo;
 * replay restores them in place and preserves the identity of the element. {@link #fields()} names
 * every field the writes rewrite, and the element changed nowhere else: the span sweep, the key
 * maintenance and the chain walk judge the change by it.
 *
 * <p>A final class and not a record, because a record's canonical constructor cannot be less
 * accessible than the record (JLS §8.10.4), and only {@link #begin} and {@link Pending#finish()}
 * may take the clones, which makes them clones of one element by construction.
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
     * {@code fields} names every field the writes made before {@link Pending#finish()} rewrite.
     * {@link #beforeElement()} holds the state of {@code element} at the time of this call.
     */
    public static Pending begin(Line line, int index, StaffElement element, Set<ElementField> fields) {
        return new Pending(line, index, fields, element, element.clone());
    }

    /**
     * A modification whose writes are being made: {@link #finish()} takes the "after" snapshot of
     * the same element whose "before" snapshot {@link #begin} took.
     */
    public static final class Pending {

        private final Line line;
        private final int index;
        private final Set<ElementField> fields;
        private final StaffElement element;
        private final StaffElement beforeElement;

        private Pending(Line line, int index, Set<ElementField> fields, StaffElement element,
                        StaffElement beforeElement) {
            this.line = line;
            this.index = index;
            this.fields = fields;
            this.element = element;
            this.beforeElement = beforeElement;
        }

        /** Requires that every write the record describes has been made to the element. */
        public ElementModification finish() {
            return new ElementModification(line, index, fields, beforeElement, element.clone());
        }
    }

    @Override
    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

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
