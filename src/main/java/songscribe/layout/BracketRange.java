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

import java.awt.font.GlyphVector;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import songscribe.engraving.EngravingConstants;
import songscribe.font.TextMeasurement;

/**
 * The x-range of a single visual bracket of an ending, in the line's layout space.
 *
 * @param x1Ss X of the left leg's path, in staff spaces
 * @param x2Ss X of the right edge's path, where the right leg is drawn when there is one
 */
public record BracketRange(double x1Ss, double x2Ss, BracketRange.Closure closure) {

    /** Whether a bracket has a right leg. */
    public enum Closure {
        OPEN,
        CLOSED
    }

    /** Which of an ending's two brackets a bracket is. */
    public enum Slot {
        FIRST("1."),
        SECOND("2.");

        private final GlyphVector labelGlyphs;
        private final Rectangle2D labelBoundsSs;

        Slot(String label) {
            labelGlyphs = TextMeasurement.glyphVector(label, EndingBracketGeometry.ENDING_FONT);
            labelBoundsSs = TextMeasurement.requireVisualBounds(label, EndingBracketGeometry.ENDING_FONT);
        }

        /**
         * The ink of the number and the ink of the period are apart by
         * {@value EndingBracketGeometry#LABEL_TRACKING} of the font size.
         *
         * @return the glyphs of the label, which the caller does not change
         */
        public GlyphVector labelGlyphs() {
            return labelGlyphs;
        }

        private Rectangle2D labelBoundsSs() {
            return labelBoundsSs;
        }
    }

    /**
     * The two brackets of one ending.
     *
     * @param first the first bracket, from the element the ending opens on to the split
     * @param second the second bracket, from the split to the ending's end
     */
    public record Pair(BracketRange first, BracketRange second) {

        public BracketRange get(Slot slot) {
            return switch (slot) {
                case FIRST -> first;
                case SECOND -> second;
            };
        }

        /**
         * @return the horizontal extent of the ending's ink: from half a stroke
         *         ({@link EngravingConstants#VOLTA_BRACKET_SS}) left of the first bracket's
         *         {@link BracketRange#x1Ss} to half a stroke right of the second bracket's
         *         {@link BracketRange#x2Ss}, whether or not that bracket is closed
         */
        public Footprint inkFootprint() {
            return Footprint.spanning(
                first.x1Ss() - EndingBracketGeometry.HALF_STROKE_SS,
                second.x2Ss() + EndingBracketGeometry.HALF_STROKE_SS);
        }

        /**
         * Every region describes ink, so that higher stacking layers can nestle into the open space
         * between each bracket's arm, its legs and its label. The mark's left edge is that of
         * {@link #inkFootprint}, and its top edge is the top of the arms' ink.
         * <p>
         * Each bracket contributes:
         * <ul>
         *   <li>the top arm: from half a stroke ({@link EngravingConstants#VOLTA_BRACKET_SS}) left of
         *       {@link BracketRange#x1Ss} to half a stroke right of {@link BracketRange#x2Ss}, one
         *       stroke high;</li>
         *   <li>the left leg: one stroke wide around {@link BracketRange#x1Ss}, from the arm's ink
         *       top down to {@value EndingBracketGeometry#VOLTA_TICK_HEIGHT_SS} staff spaces below
         *       the arm's path;</li>
         *   <li>the right leg, only when the bracket is closed: the same, around
         *       {@link BracketRange#x2Ss};</li>
         *   <li>the label: the visual bounds of {@link Slot#labelGlyphs} placed at
         *       {@link BracketRange#labelOriginSs}.</li>
         * </ul>
         */
        public MarkRegions collisionRegions() {
            var markXSs = inkFootprint().xSs();
            var regions = new ArrayList<CollisionRegion>();

            for (var slot : Slot.values()) {
                regions.addAll(get(slot).computeBracketRegions(slot, markXSs));
            }

            return new MarkRegions(regions);
        }

        public Pair shiftedBy(double dxSs) {
            return new Pair(first.shiftedBy(dxSs), second.shiftedBy(dxSs));
        }
    }

    /**
     * @return the polyline of the bracket's path, with the Y of the arm's path as zero: the bottom
     *         of the left leg, the left corner, the end of the arm and, only on a closed bracket, the
     *         bottom of the right leg. Each leg ends
     *         {@value EndingBracketGeometry#VOLTA_TICK_HEIGHT_SS} staff spaces below the arm's path.
     *         The arm ends at {@link #x2Ss} on a closed bracket, where the right leg is centered, and
     *         half a stroke ({@link EngravingConstants#VOLTA_BRACKET_SS}) past it on an open one, so
     *         that the ink of either arm ends at the same X.
     */
    public Point2D[] pathSs() {
        var outlineSs = outlineSs();
        var leftXSs = outlineSs.getMinX();
        var rightXSs = outlineSs.getMaxX();
        var topYSs = outlineSs.getMinY();
        var bottomYSs = outlineSs.getMaxY();

        var pathSs = new ArrayList<Point2D>(List.of(
            new Point2D.Double(leftXSs, bottomYSs),
            new Point2D.Double(leftXSs, topYSs),
            new Point2D.Double(rightXSs, topYSs)));

        if (closure == Closure.CLOSED) {
            pathSs.add(new Point2D.Double(rightXSs, bottomYSs));
        }

        return pathSs.toArray(new Point2D[0]);
    }

    private Rectangle2D outlineSs() {
        var armEndXSs = closure == Closure.CLOSED
            ? x2Ss
            : x2Ss + EndingBracketGeometry.HALF_STROKE_SS;

        return new Rectangle2D.Double(
            x1Ss, 0, armEndXSs - x1Ss, EndingBracketGeometry.VOLTA_TICK_HEIGHT_SS);
    }

    /**
     * @return the glyph origin of the label, with the Y of the arm's path as zero. Its X is
     *         {@value EndingBracketGeometry#LABEL_X_INSET_SS} staff spaces right of the left leg's
     *         path, and its Y puts the top of the label's ink
     *         {@value EndingBracketGeometry#LABEL_Y_OFFSET_SS} staff spaces below the arm's path.
     */
    public Point2D labelOriginSs(Slot slot) {
        return new Point2D.Double(
            x1Ss + EndingBracketGeometry.LABEL_X_INSET_SS,
            EndingBracketGeometry.LABEL_Y_OFFSET_SS + TextMeasurement.inkAscent(slot.labelBoundsSs()));
    }

    BracketRange shiftedBy(double dxSs) {
        return new BracketRange(x1Ss + dxSs, x2Ss + dxSs, closure);
    }

    /**
     * @param markXSs X of the left edge of the ending's ink, which the regions are relative to
     */
    private List<CollisionRegion> computeBracketRegions(Slot slot, double markXSs) {
        var strokeSs = EngravingConstants.VOLTA_BRACKET_SS;
        var halfStrokeSs = EndingBracketGeometry.HALF_STROKE_SS;
        var isClosed = closure == Closure.CLOSED;
        var outlineSs = outlineSs();
        var leftInkXSs = outlineSs.getMinX() - halfStrokeSs;
        var topInkYSs = outlineSs.getMinY() - halfStrokeSs;
        var rightInkXSs = x2Ss + halfStrokeSs;

        // GraphicUtils.drawPath ends the ink exactly on the end of the path, so the lower end of a
        // leg does not reach past the outline.
        var legHeightSs = outlineSs.getMaxY() - topInkYSs;

        var inkAreasSs = new ArrayList<Rectangle2D>();
        inkAreasSs.add(new Rectangle2D.Double(leftInkXSs, topInkYSs, rightInkXSs - leftInkXSs, strokeSs));
        inkAreasSs.add(new Rectangle2D.Double(leftInkXSs, topInkYSs, strokeSs, legHeightSs));

        if (isClosed) {
            inkAreasSs.add(new Rectangle2D.Double(
                outlineSs.getMaxX() - halfStrokeSs, topInkYSs, strokeSs, legHeightSs));
        }

        var labelOriginSs = labelOriginSs(slot);
        var labelBoundsSs = slot.labelBoundsSs();
        inkAreasSs.add(new Rectangle2D.Double(
            labelOriginSs.getX() + labelBoundsSs.getX(),
            labelOriginSs.getY() + labelBoundsSs.getY(),
            labelBoundsSs.getWidth(),
            labelBoundsSs.getHeight()));

        return inkAreasSs.stream()
            .map(areaSs -> new CollisionRegion(
                areaSs.getX() - markXSs, areaSs.getY() - topInkYSs, areaSs.getWidth(), areaSs.getHeight()))
            .toList();
    }
}
