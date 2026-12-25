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
import java.awt.geom.Line2D;
import java.util.function.DoubleUnaryOperator;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Tuplet;
import songscribe.engraving.TupletMetrics;
import songscribe.hit.HitTarget;
import songscribe.layout.Footprint;
import songscribe.layout.TupletGeometry;
import songscribe.shape.TupletBracketShape;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

public final class TupletRenderer {

    private static final double TUPLET_NUMBER_GAP_SS = 0.5;

    private static final TupletRenderer INSTANCE = new TupletRenderer();

    private TupletRenderer() {
    }

    public static TupletRenderer getInstance() {
        return INSTANCE;
    }

    public void renderTupletsFromLine(
        Graphics2D g2,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        var layoutResult = invariants.layoutResult();

        for (var entry : layoutResult.decorationLayouts().tuplets().entrySet()) {
            var tuplet = entry.getKey();
            var bracketFrame = TupletGeometry.BracketFrame.from(tuplet, entry.getValue(), layoutResult);
            var stretch = SpanStretch.between(
                Footprint.spanning(bracketFrame.leftArmXSs(), bracketFrame.rightArmXSs()),
                new SpanStretch.EndShifts(
                    PreviewShift.shiftSsAt(previewShift, tuplet.requireAnchorElementIndex()),
                    PreviewShift.shiftSsAt(previewShift, tuplet.requireEndElementIndex())));

            new TupletDrawing(g2, invariants, tuplet, bracketFrame, stretch).draw();
        }
    }

    /**
     * @param g2           graphics context, with the scale transform applied
     * @param bracketFrame the tuplet's bracket edges and sloped top, in layout space
     */
    private record TupletDrawing(
        Graphics2D g2,
        LineInvariants invariants,
        Tuplet tuplet,
        TupletGeometry.BracketFrame bracketFrame,
        SpanStretch stretch
    ) {

        void draw() {
            var grade = tuplet.getGrade().number();
            var style = TupletGeometry.Style.from(tuplet);
            var leftArmXSs = stretch.drawn().xSs();
            var rightArmXSs = stretch.drawn().rightXSs();

            // The number keeps its offset from the middle of the arms.
            var laidOut = stretch.laidOut();
            var gapCenterXSs = bracketFrame.numberCenterXSs(style)
                + (leftArmXSs + rightArmXSs - laidOut.xSs() - laidOut.rightXSs()) / 2;

            // Shape the number once; its bounds drive both the bracket gap and centering
            var glyphVector = TupletGeometry.TUPLET_FONT.createGlyphVector(
                g2.getFontRenderContext(), String.valueOf(grade));
            var inkBounds = glyphVector.getVisualBounds();
            var halfGapSs = glyphVector.getLogicalBounds().getWidth() / 2.0 + TUPLET_NUMBER_GAP_SS;

            var thicknessSs = TupletMetrics.BRACKET_STROKE_SS;

            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(invariants.highlights().decorationColor(new HitTarget.Tuplet(tuplet)));

                double numberBaselineYSs;

                if (style == TupletGeometry.Style.NUMBER_ONLY) {
                    // Number-only: no arms, but the box top is reserved sloped, so evaluate it at
                    // the gap center along the slope. Placing the ink top at the flat left-endpoint
                    // Y instead drops the number onto an ascending beam at the center.
                    var boxTopAtCenterYSs =
                        invariants.layoutYToComponentYSs(
                            bracketFrame.boxTopYAtSs(stretch.laidOutXSs(gapCenterXSs)));
                    numberBaselineYSs = boxTopAtCenterYSs - inkBounds.getY();
                } else {
                    // Bracketed: the bracket line sits inside the box at inkH/2 from the top, then
                    // tilts by the slope. Evaluate the line at each corner X.
                    var gapLeftXSs = gapCenterXSs - halfGapSs;
                    var gapRightXSs = gapCenterXSs + halfGapSs;

                    // The layout-to-component conversion is a pure translation, so converting each
                    // Y the frame gives keeps the line straight.
                    DoubleUnaryOperator lineYAtSs = xSs ->
                        invariants.layoutYToComponentYSs(
                            bracketFrame.bracketLineYAtSs(stretch.laidOutXSs(xSs)));

                    var leftBracketYSs = lineYAtSs.applyAsDouble(leftArmXSs);
                    var rightBracketYSs = lineYAtSs.applyAsDouble(rightArmXSs);
                    var gapLeftYSs = lineYAtSs.applyAsDouble(gapLeftXSs);
                    var gapRightYSs = lineYAtSs.applyAsDouble(gapRightXSs);

                    // Each vertical arm hangs straight down from its own sloped corner. drawPath lands
                    // ink exactly on the endpoint it is given, so it gets the bottom of the arm's ink.
                    var leftArmBottomYSs = invariants.layoutYToComponentYSs(
                        bracketFrame.armInkBottomYAtSs(stretch.laidOutXSs(leftArmXSs)));
                    var rightArmBottomYSs = invariants.layoutYToComponentYSs(
                        bracketFrame.armInkBottomYAtSs(stretch.laidOutXSs(rightArmXSs)));

                    // Each side is a single path so its arm corner joins cleanly: down the vertical
                    // arm, up to the corner, then across to the number gap. The number gap splits
                    // the bracket into two separate paths.
                    GraphicUtils.drawPath(g2,
                        TupletBracketShape.leftArm(
                            new Line2D.Double(leftArmXSs, leftBracketYSs, gapLeftXSs, gapLeftYSs),
                            leftArmBottomYSs),
                        thicknessSs);

                    GraphicUtils.drawPath(g2,
                        TupletBracketShape.rightArm(
                            new Line2D.Double(gapRightXSs, gapRightYSs, rightArmXSs, rightBracketYSs),
                            rightArmBottomYSs),
                        thicknessSs);

                    // Number is centered on the sloped line at the gap center (off the geometric
                    // midpoint by the italic correction), so it sits on the bracket as it tilts.
                    var numberYSs = lineYAtSs.applyAsDouble(gapCenterXSs);
                    numberBaselineYSs = numberYSs - inkBounds.getCenterY();
                }

                var numberXSs = (float) (gapCenterXSs - inkBounds.getWidth() / 2.0);
                g2.drawGlyphVector(glyphVector, numberXSs, (float) numberBaselineYSs);
            }
        }
    }
}
