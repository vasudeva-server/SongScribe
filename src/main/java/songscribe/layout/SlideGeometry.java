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

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.Slide;

/**
 * Layout-time geometry for the two {@link Slide} kinds attached to a note: a connecting
 * {@link Slide#GLISSANDO} and a trailing {@link Slide#FALL}. Stateless arithmetic in staff spaces.
 */
public final class SlideGeometry {

    public static final double MIN_RECT_LENGTH_SS = 0.75;

    public static final double GLISSANDO_DRAWN_GAP_SS = 0.4;

    /**
     * Mirrors LilyPond's {@code BendAfter} padding. Shared by {@code SlideRenderer} (the drawn gap)
     * and {@code ElementColumnBuilder} (the layout reservation for a fall).
     */
    public static final double FALL_GAP_SS = 0.5;

    private static final double GLISSANDO_MIN_LENGTH_SS = 1.0;

    public static final double MIN_GLISSANDO_RESERVATION_SS =
        GLISSANDO_MIN_LENGTH_SS + 2 * GLISSANDO_DRAWN_GAP_SS;

    private SlideGeometry() {
    }

    /**
     * The points of a note at which a slide attaches, in layout space.
     *
     * @param inkExtent the accidental, the notehead and the dots. It has no ledger lines and no flag,
     *                  because a glissando, pinned at the Y of the notehead center, never meets them
     */
    public record NoteAnchors(Footprint inkExtent, double centerYSs) {}

    public static NoteAnchors noteAnchorsAt(NoteElement note, double elementXSs, Beaming beaming) {
        return new NoteAnchors(
            Footprint.spanning(
                elementXSs + NoteGeometry.inkLeftSs(note),
                elementXSs + DotGeometry.dotsRightExtentSs(note, beaming)),
            note.getStaffPosition().toSs());
    }

    /**
     * Null if the glissando is too short to render.
     *
     * @param target null when there is no following note to connect to
     */
    public static SlideLayout.@Nullable Glissando computeGlissando(
        NoteAnchors source, @Nullable NoteAnchors target
    ) {
        if (target == null) {
            return null;
        }

        var attachStartX = source.inkExtent().rightXSs();
        var attachStartY = source.centerYSs();
        var attachEndX = target.inkExtent().xSs();
        var attachEndY = target.centerYSs();

        var dx = attachEndX - attachStartX;
        var dy = attachEndY - attachStartY;
        var attachLength = Math.hypot(dx, dy);

        var gap = GLISSANDO_DRAWN_GAP_SS;

        if (attachLength <= 2 * gap) {
            return null;
        }

        var unitX = dx / attachLength;
        var unitY = dy / attachLength;

        var startX = attachStartX + unitX * gap;
        var startY = attachStartY + unitY * gap;
        var endX = attachEndX - unitX * gap;
        var endY = attachEndY - unitY * gap;

        var length = attachLength - 2 * gap;

        if (length < MIN_RECT_LENGTH_SS) {
            return null;
        }

        var angle = Math.atan2(dy, dx);

        return new SlideLayout.Glissando(startX, startY, endX, endY, angle, length);
    }

    public static SlideLayout.Fall computeFall(NoteAnchors source) {
        return new SlideLayout.Fall(source.inkExtent().rightXSs() + FALL_GAP_SS, source.centerYSs());
    }
}
