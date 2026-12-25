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

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import songscribe.engraving.EngravingConstants;
import songscribe.font.TextMeasurement;
import songscribe.shape.EndingBracketShape;

/**
 * The x-range of a single visual bracket of an ending, in the line's layout space.
 *
 * @param x1Ss X of the left leg's path, in staff spaces
 * @param x2Ss X of the right edge's path, where the right leg is drawn when there is one
 */
public record BracketRange(double x1Ss, double x2Ss, EndingBracketShape.Closure closure) {

    /** Which of an ending's two brackets a bracket is. */
    public enum Slot {
        FIRST("1."),
        SECOND("2.");

        private final String label;
        private final Rectangle2D labelBoundsSs;

        Slot(String label) {
            this.label = label;
            labelBoundsSs = TextMeasurement.requireVisualBounds(label, EndingBracketGeometry.ENDING_FONT);
        }

        public String label() {
            return label;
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
         *         ({@link EndingBracketGeometry#HALF_STROKE_SS}) left of the first bracket's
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
         * between each bracket's arm, its legs and its label. The path is stroked
         * {@link EngravingConstants#VOLTA_BRACKET_SS} wide and centered on itself, so each stroke's
         * ink reaches half that width past the path on both sides, horizontally as well as
         * vertically. The mark's left edge is that of {@link #inkFootprint}, and its top edge is the
         * top of the arms' ink.
         * <p>
         * Each bracket contributes:
         * <ul>
         *   <li>the top arm: from half a stroke left of {@link BracketRange#x1Ss} to half a stroke
         *       right of {@link BracketRange#x2Ss}, one stroke high — an open arm's capped end and a
         *       closed bracket's right leg reach the same X;</li>
         *   <li>the left leg: one stroke wide around {@link BracketRange#x1Ss}, from the arm's ink
         *       top down to {@value EndingBracketGeometry#VOLTA_TICK_HEIGHT_SS} staff spaces below
         *       the arm's path, where the leg's capped end stops;</li>
         *   <li>the right leg, only when the bracket is closed: the same, around
         *       {@link BracketRange#x2Ss};</li>
         *   <li>the label's ink box, drawn {@value EndingBracketGeometry#LABEL_X_INSET_SS} staff
         *       spaces right of the left leg's path and
         *       {@value EndingBracketGeometry#LABEL_Y_OFFSET_SS} below the arm's.</li>
         * </ul>
         */
        public MarkRegions collisionRegions() {
            var firstX1Ss = first.x1Ss();
            var regions = new ArrayList<CollisionRegion>();

            for (var slot : Slot.values()) {
                var bracket = get(slot);
                regions.addAll(bracket.computeBracketRegions(slot, bracket.x1Ss() - firstX1Ss));
            }

            return new MarkRegions(regions);
        }

        Pair shiftedBy(double dxSs) {
            return new Pair(first.shiftedBy(dxSs), second.shiftedBy(dxSs));
        }
    }

    /**
     * @return the X where the path of the arm ends: {@link #x2Ss} on a closed bracket, where its
     *         right leg is centered, and half a stroke past it on an open one, so that the ink of
     *         either arm ends at the same X
     */
    public double armEndXSs() {
        return closure == EndingBracketShape.Closure.CLOSED
            ? x2Ss
            : x2Ss + EndingBracketGeometry.HALF_STROKE_SS;
    }

    BracketRange shiftedBy(double dxSs) {
        return new BracketRange(x1Ss + dxSs, x2Ss + dxSs, closure);
    }

    /**
     * @param xBaseSs offset of this bracket's left ink edge from the ending's left edge
     */
    private List<CollisionRegion> computeBracketRegions(Slot slot, double xBaseSs) {
        var bracketThicknessSs = EngravingConstants.VOLTA_BRACKET_SS;
        var rightLegInkXSs = xBaseSs + x2Ss - x1Ss;
        var regions = new ArrayList<CollisionRegion>(4);

        regions.add(new CollisionRegion(
            xBaseSs, 0,
            rightLegInkXSs + bracketThicknessSs - xBaseSs, bracketThicknessSs));

        // The legs hang from the arm. Their lower ends are the stroked path's caps, which
        // drawPath insets so that the ink stops on the endpoint rather than bulging past it.
        var legHeightSs = EndingBracketGeometry.VOLTA_TICK_HEIGHT_SS + EndingBracketGeometry.HALF_STROKE_SS;

        regions.add(new CollisionRegion(
            xBaseSs, 0, bracketThicknessSs, legHeightSs));

        if (closure == EndingBracketShape.Closure.CLOSED) {
            regions.add(new CollisionRegion(
                rightLegInkXSs, 0, bracketThicknessSs, legHeightSs));
        }

        // Label (e.g. "1." or "2."), drawn from its glyph origin, so its ink starts at the
        // bounds' own X past that origin.
        var labelBounds = slot.labelBoundsSs();
        regions.add(new CollisionRegion(
            xBaseSs + EndingBracketGeometry.HALF_STROKE_SS + EndingBracketGeometry.LABEL_X_INSET_SS
                + labelBounds.getX(),
            EndingBracketGeometry.HALF_STROKE_SS + EndingBracketGeometry.LABEL_Y_OFFSET_SS,
            labelBounds.getWidth(), TextMeasurement.inkHeight(labelBounds)));

        return regions;
    }
}
