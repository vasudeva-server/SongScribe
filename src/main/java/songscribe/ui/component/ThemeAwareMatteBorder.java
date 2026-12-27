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
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Insets;
import java.util.Set;
import javax.swing.border.AbstractBorder;

import org.jspecify.annotations.Nullable;

import songscribe.ui.FlatLafKey;

/** A matte border whose color follows a change of the look and feel. */
public class ThemeAwareMatteBorder extends AbstractBorder {

    /** A side of a component that can get a line. */
    public enum Side { TOP, LEFT, BOTTOM, RIGHT }

    private static final int LINE_WIDTH_VIEW_PX = 1;

    private final Set<Side> sides;
    private final FlatLafKey<Color> colorKey;

    public ThemeAwareMatteBorder(Set<Side> sides, FlatLafKey<Color> colorKey) {
        this.sides = Set.copyOf(sides);
        this.colorKey = colorKey;
    }

    private int widthViewPx(Side side) {
        return sides.contains(side) ? LINE_WIDTH_VIEW_PX : 0;
    }

    @Override
    public void paintBorder(@Nullable Component c, Graphics g, int x, int y, int width, int height) {
        g.setColor(colorKey.get());

        for (var side : sides) {
            switch (side) {
                case TOP -> g.fillRect(x, y, width, LINE_WIDTH_VIEW_PX);
                case LEFT -> g.fillRect(x, y, LINE_WIDTH_VIEW_PX, height);
                case BOTTOM -> g.fillRect(x, y + height - LINE_WIDTH_VIEW_PX, width, LINE_WIDTH_VIEW_PX);
                case RIGHT -> g.fillRect(x + width - LINE_WIDTH_VIEW_PX, y, LINE_WIDTH_VIEW_PX, height);
            }
        }
    }

    @Override
    public Insets getBorderInsets(@Nullable Component c, Insets insets) {
        insets.set(
            widthViewPx(Side.TOP),
            widthViewPx(Side.LEFT),
            widthViewPx(Side.BOTTOM),
            widthViewPx(Side.RIGHT)
        );
        return insets;
    }

    @Override
    public boolean isBorderOpaque() {
        return true;
    }
}
