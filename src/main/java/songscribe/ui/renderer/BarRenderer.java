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

public final class BarRenderer implements ElementRenderer<BarElement> {

    private static final BarRenderer INSTANCE = new BarRenderer();

    private BarRenderer() {
    }

    public static BarRenderer getInstance() {
        return INSTANCE;
    }

    @Override
    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        BarElement element,
        Graphics2D g2
    ) {
        var barXSs = frame.resolveElementXSs(element, invariants);

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(barXSs, invariants.getMiddleLineYSs());
            drawStrokes(g2, element.bar(), new Point2D.Double());
        }
    }

    /**
     * The one definition of a single barline, so one drawn from something other than an element
     * (a {@code CautionaryKeySignature}'s) cannot differ in thickness or height.
     *
     * @param g2       Graphics context, in staff-space units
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
                case DOTS -> RenderingUtils.drawBravuraGlyph(
                    g2, SMuFLGlyph.REPEAT_DOTS, new Point2D.Double(xSs, bottomYSs));
            }

            xSs += stroke.widthSs() + BarStroke.SEPARATION_SS;
        }
    }

}
