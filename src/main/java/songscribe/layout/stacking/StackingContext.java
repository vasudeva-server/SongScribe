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

package songscribe.layout.stacking;

import java.util.List;

import songscribe.dom.Line;
import songscribe.engraving.Staff;
import songscribe.layout.ColumnsByElement;
import songscribe.layout.ElementColumn;
import songscribe.layout.LayoutResultBuilder;

/**
 * Shared context passed to all stacking delegates.
 */
public class StackingContext {

    private final List<ElementColumn> columns;
    private final ColumnsByElement columnsByElement;
    private final Line line;
    private final LayoutResultBuilder builder;
    // Starts at the staff bottom (STAFF_HALF_SS, middle-relative) so an empty line contributes no
    // below-staff content.
    private double botContentExtentSs = Staff.STAFF_HALF_SS;

    public StackingContext(
            List<ElementColumn> columns,
            Line line,
            LayoutResultBuilder builder) {
        this.columns = columns;
        this.line = line;
        this.builder = builder;
        columnsByElement = builder.columnsByElement();
    }

    public List<ElementColumn> getColumns() {
        return columns;
    }

    public ColumnsByElement getColumnsByElement() {
        return columnsByElement;
    }

    public Line getLine() {
        return line;
    }

    public LayoutResultBuilder getBuilder() {
        return builder;
    }

    public double getBotContentExtentSs() {
        return botContentExtentSs;
    }

    public void updateBotContentExtentSs(double botSs) {
        if (botSs > botContentExtentSs) {
            botContentExtentSs = botSs;
        }
    }

}
