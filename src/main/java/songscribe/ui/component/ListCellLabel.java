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
package songscribe.ui.component;

import java.awt.Color;
import javax.swing.JLabel;
import javax.swing.JList;

/**
 * The base of a list cell that paints itself: in the selection colors of its list when it is
 * selected, and otherwise in the colors of its list, unless a subclass gives others.
 */
public abstract class ListCellLabel extends JLabel {

    /** The background and foreground of a list cell. */
    public record CellColors(Color background, Color foreground) {}

    protected ListCellLabel() {
        setOpaque(true);
    }

    /**
     * Must be called each time the cell is handed out, also for a cell that already had these
     * colors: a combo box overwrites the colors of the cell that it paints as its closed value.
     */
    public final void applySelectionColors(JList<?> list, boolean isSelected) {
        var colors = isSelected
            ? new CellColors(list.getSelectionBackground(), list.getSelectionForeground())
            : unselectedColors(list);
        setBackground(colors.background());
        setForeground(colors.foreground());
    }

    protected CellColors unselectedColors(JList<?> list) {
        return new CellColors(list.getBackground(), list.getForeground());
    }
}
