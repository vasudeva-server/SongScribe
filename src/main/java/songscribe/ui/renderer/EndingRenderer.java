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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ending;
import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.BracketRange;
import songscribe.layout.EndingBracketGeometry;
import songscribe.shape.EndingBracketShape;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

public final class EndingRenderer {

    private static final EndingRenderer INSTANCE = new EndingRenderer();

    private EndingRenderer() {
    }

    public static EndingRenderer getInstance() {
        return INSTANCE;
    }

    public void renderEndings(
        Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift
    ) {
        for (var entry : invariants.layoutResult().decorationLayouts().endings().entrySet()) {
            var volta = entry.getValue();
            var armPathYSs = invariants.layoutYToComponentYSs(
                volta.ySs() + EndingBracketGeometry.HALF_STROKE_SS);

            // The color depends only on the ending, so resolve it once rather than per bracket.
            var ending = entry.getKey();
            var color = invariants.highlights().decorationColor(new HitTarget.Ending(ending));

            var drawing = new EndingDrawing(g2, armPathYSs, color);

            for (var slot : BracketRange.Slot.values()) {
                drawing.drawBracket(shifted(volta.brackets().get(slot), slot, ending, previewShift), slot);
            }
        }
    }

    private static BracketRange shifted(
        BracketRange bracket, BracketRange.Slot slot, Ending ending, @Nullable PreviewShift previewShift
    ) {
        if (previewShift == null) {
            return bracket;
        }

        var splitIndex = ending.getSplitIndex();
        var startIndex = splitIndex;
        var endIndex = splitIndex;

        switch (slot) {
            case FIRST -> startIndex = ending.getOpeningElementIndex();
            case SECOND -> endIndex = ending.getClosingElementIndex();
        }

        return new BracketRange(
            bracket.x1Ss() + PreviewShift.shiftSsAt(previewShift, startIndex),
            bracket.x2Ss() + PreviewShift.shiftSsAt(previewShift, endIndex),
            bracket.closure());
    }

    private record EndingDrawing(Graphics2D g2, double armPathYSs, Color color) {

        void drawBracket(BracketRange bracket, BracketRange.Slot slot) {
            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(color);

                var outlineSs = bracket.outlineSs();
                var placedOutlineSs = new Rectangle2D.Double(
                    outlineSs.getX(), armPathYSs + outlineSs.getY(), outlineSs.getWidth(), outlineSs.getHeight());

                GraphicUtils.drawPath(
                    g2,
                    EndingBracketShape.points(placedOutlineSs, bracket.closure()),
                    EngravingConstants.VOLTA_BRACKET_SS);

                g2.setFont(EndingBracketGeometry.ENDING_FONT);
                var label = slot.label();
                // Deliberately the paint-time render context rather than TextMeasurement's: the
                // digit-to-period gap below is widened by one device pixel, read from this
                // graphics' own transform, and the vector is drawn into this same graphics. Both
                // the gap and the ink must land in the coordinate space this transform defines,
                // which is the space only this context describes.
                var glyphVector = EndingBracketGeometry.ENDING_FONT.createGlyphVector(
                    g2.getFontRenderContext(), label);

                var onePixelSs = 1.0 / g2.getTransform().getScaleX();
                var periodPos = glyphVector.getGlyphPosition(1);
                glyphVector.setGlyphPosition(1, new Point2D.Double(
                    periodPos.getX() + onePixelSs, periodPos.getY()));

                var labelOriginSs = bracket.labelOriginSs(slot);
                g2.drawGlyphVector(
                    glyphVector,
                    (float) labelOriginSs.getX(),
                    (float) (armPathYSs + labelOriginSs.getY()));
            }
        }
    }
}
