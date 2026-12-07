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

package songscribe.layout;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;

/**
 * The columns of one line's layout, looked up by the element each column lays out.
 *
 * <p>Layout builds one column for every element of the line, so a lookup of an element of the line
 * uses {@link #require}: a missing column there is a defect in the layout, not a state of the
 * song. {@link #find} is for a caller that can ask about an element the line does not hold.
 */
public final class ColumnsByElement {

    private final Map<StaffElement, ElementColumn> columns;

    private ColumnsByElement(Map<StaffElement, ElementColumn> columns) {
        this.columns = columns;
    }

    /**
     * @param columns the columns of one line, one for each element
     */
    public static ColumnsByElement of(List<ElementColumn> columns) {
        var byElement = new HashMap<StaffElement, ElementColumn>(columns.size() * 2);

        for (var column : columns) {
            byElement.put(column.getElement(), column);
        }

        return new ColumnsByElement(Map.copyOf(byElement));
    }

    /**
     * @param element an element of the line these columns lay out
     * @throws IllegalStateException when no column lays out {@code element}
     */
    public ElementColumn require(StaffElement element) {
        var column = columns.get(element);

        if (column == null) {
            throw new IllegalStateException("no column for " + element + " in the line being laid out");
        }

        return column;
    }

    /**
     * @return {@code null} when no column lays out {@code element}, as for an element of another
     *     line or one not yet inserted
     */
    public @Nullable ElementColumn find(StaffElement element) {
        return columns.get(element);
    }

    /** @return the columns, in no order */
    public Collection<ElementColumn> columns() {
        return columns.values();
    }

    public int size() {
        return columns.size();
    }
}
