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

package songscribe.util;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;

import com.google.errorprone.annotations.MustBeClosed;

/**
 * A try-with-resources scope that leaves the paint, font, stroke and transform of a
 * {@link Graphics2D} as it found them. It restores nothing else: a clip needs a {@link ClipScope},
 * and rendering hints need a copy of the graphics.
 */
public final class GraphicsState implements AutoCloseable {

    private final Graphics2D g2;
    private final Paint paint;
    private final Font font;
    private final Stroke stroke;
    private final AffineTransform transform;

    private GraphicsState(Graphics2D g2) {
        this.g2 = g2;
        paint = g2.getPaint();
        font = g2.getFont();
        stroke = g2.getStroke();
        transform = g2.getTransform();
    }

    @MustBeClosed
    public static GraphicsState save(Graphics2D g2) {
        return new GraphicsState(g2);
    }

    static void restoreTransform(Graphics2D g2, AffineTransform saved) {
        // SunGraphics2D.setTransform drops its cached font data even when the transform is the same.
        if (!g2.getTransform().equals(saved)) {
            g2.setTransform(saved);
        }
    }

    @Override
    public void close() {
        restoreTransform(g2, transform);
        g2.setStroke(stroke);
        g2.setFont(font);
        g2.setPaint(paint);
    }
}
