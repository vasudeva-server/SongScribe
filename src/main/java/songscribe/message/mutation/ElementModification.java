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

import java.util.EnumSet;

import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Field changes on an existing element. {@link #beforeElement()} and {@link #afterElement()} are
 * clones of one element, taken around the mutator, and are the source of truth for undo and redo;
 * replay restores them in place and preserves the identity of the element.
 *
 * <p>A final class and not a record, because a record's canonical constructor cannot be less
 * accessible than the record (JLS §8.10.4), and only {@link #recording} may take the clones.
 */
public final class ElementModification implements LineScopedMutation {

    private final Line line;
    private final int index;
    private final EnumSet<ElementField> fields;
    private final StaffElement beforeElement;
    private final StaffElement afterElement;

    private ElementModification(Line line, int index, EnumSet<ElementField> fields,
                                StaffElement beforeElement, StaffElement afterElement) {
        this.line = line;
        this.index = index;
        this.fields = fields;
        this.beforeElement = beforeElement;
        this.afterElement = afterElement;
    }

    /**
     * Requires an open edit on {@code line}'s song, because {@code mutator} runs here and writes
     * the element.
     *
     * @param fields every field of the element at {@code index} that {@code mutator} rewrites; it
     *               rewrites nothing outside them
     */
    public static ElementModification recording(Line line, int index, EnumSet<ElementField> fields,
                                                Runnable mutator) {
        var element = line.getElement(index);
        var beforeElement = element.clone();
        mutator.run();
        var afterElement = element.clone();
        return new ElementModification(line, index, fields, beforeElement, afterElement);
    }

    @Override
    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

    public EnumSet<ElementField> fields() {
        return fields;
    }

    public StaffElement beforeElement() {
        return beforeElement;
    }

    public StaffElement afterElement() {
        return afterElement;
    }

    public ElementModification inverse() {
        return new ElementModification(line, index, fields, afterElement, beforeElement);
    }
}
