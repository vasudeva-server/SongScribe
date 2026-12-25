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

import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;

import com.google.errorprone.annotations.MustBeClosed;
import org.jspecify.annotations.Nullable;

/**
 * A scope in which a {@link Graphics2D} paints only where both a shape and the clip it already had
 * allow. It leaves the clip and the transform as it found them. It restores nothing else: paint,
 * font and stroke need a {@link GraphicsState}.
 */
public final class ClipScope implements AutoCloseable {

    private final Graphics2D g2;
    private final AffineTransform transform;

    /** Null means that nothing clips the graphics. */
    private final @Nullable Shape clip;

    private ClipScope(Graphics2D g2) {
        this.g2 = g2;
        transform = g2.getTransform();
        clip = g2.getClip();
    }

    /** @param shape in the user space of {@code g2} */
    @MustBeClosed
    public static ClipScope narrow(Graphics2D g2, Shape shape) {
        var scope = new ClipScope(g2);
        g2.clip(shape);
        return scope;
    }

    @Override
    public void close() {
        // The saved clip is in the user space of the saved transform, so the transform goes first.
        GraphicsState.restoreTransform(g2, transform);
        g2.setClip(clip);
    }
}
