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
package songscribe.ui.dialog;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import javax.swing.JDialog;

import org.jspecify.annotations.Nullable;

import songscribe.ui.UsableArea;

/**
 * Where the window of a dialog was, and how large, as it is kept between openings.
 *
 * @param size null where no size is kept; only a resizable window takes a stored one
 */
public record DialogGeometry(Point location, @Nullable Dimension size) {

    static DialogGeometry of(JDialog window) {
        var size = window.isResizable() ? window.getSize() : null;
        return new DialogGeometry(window.getLocation(), size);
    }

    /**
     * @param window already packed, because a stored size never makes it smaller than the size it
     *               has
     */
    void applyTo(JDialog window) {
        if (window.isResizable() && size != null) {
            var packedSize = window.getSize();
            var width = Math.max(packedSize.width, size.width);
            var height = Math.max(packedSize.height, size.height);
            var bounds = new Rectangle(location, new Dimension(width, height));
            window.setBounds(UsableArea.at(bounds.getLocation()).clamp(bounds));
        } else {
            var bounds = new Rectangle(location, window.getSize());
            window.setLocation(UsableArea.at(bounds.getLocation()).clamp(bounds).getLocation());
        }
    }
}
