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

package songscribe.ui.renderer;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import songscribe.dom.BarAppearance;
import songscribe.dom.BarElement;
import songscribe.engraving.BarStroke;
import songscribe.engraving.Staff;
import songscribe.smufl.SMuFLGlyph;
import songscribe.util.GraphicsState;

/** Renders barlines, in the color the caller set. */
public final class BarRenderer {

    private BarRenderer() {
    }

    public static void render(
        LineInvariants invariants,
        ElementFrame frame,
        BarElement element,
        Graphics2D g2
    ) {
        var barXSs = frame.resolveElementXSs(element, invariants);

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(barXSs, invariants.middleLineYSs());
            drawStrokes(g2, element.bar(), new Point2D.Double());
        }
    }

    /**
     * A single barline that belongs to no element of the line, such as a cautionary key
     * signature's, must be drawn here, so that it cannot differ in thickness or height from one
     * that does.
     *
     * @param originSs the barline's left edge on the middle staff line
     */
    public static void drawSingleBarLine(Graphics2D g2, Point2D originSs) {
        drawStrokes(g2, BarAppearance.SINGLE_BARLINE, originSs);
    }

    private static void drawStrokes(Graphics2D g2, BarAppearance appearance, Point2D originSs) {
        var topYSs = originSs.getY() - Staff.STAFF_HALF_SS;
        var bottomYSs = originSs.getY() + Staff.STAFF_HALF_SS;
        var xSs = originSs.getX();

        for (var stroke : appearance.strokes()) {
            switch (stroke) {
                case THIN, THICK ->
                    g2.fill(new Rectangle2D.Double(xSs, topYSs, stroke.widthSs(), bottomYSs - topYSs));
                case DOTS -> ScaledGlyph.atDesignSize(SMuFLGlyph.REPEAT_DOTS)
                    .draw(g2, new Point2D.Double(xSs, bottomYSs));
            }

            xSs += stroke.widthSs() + BarStroke.SEPARATION_SS;
        }
    }

}
