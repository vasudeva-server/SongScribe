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

import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.Area;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Tie;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.shape.BezierBow;
import songscribe.util.LogUtils;

/**
 * The drawn curve of a tie on one line, in layout space. A half of a tie that crosses a line break is a
 * complete arc over its own width, which returns to its baseline at the open end.
 */
public final class TieLayout {

    private static final Logger LOG = LoggerFactory.getLogger(TieLayout.class);

    // LilyPond's "position-space" tie-details are in half-staff-spaces and convert to staff
    // spaces by ×0.5 (Tie_configuration::get_transformed_bezier translates by
    // delta_y_ + staff_space·0.5·position_). Its geometric gaps are already in staff spaces.

    /** {@code height-limit} in the {@code details} of {@code Tie} in LilyPond's {@code scm/define-grobs.scm}. */
    private static final double HEIGHT_LIMIT_SS = 1.0;

    /** {@code ratio} in the {@code details} of {@code Tie} in LilyPond's {@code scm/define-grobs.scm}. */
    private static final double HEIGHT_RATIO = 0.333;

    private static final BezierBow.SlurShape SHAPE = new BezierBow.SlurShape(HEIGHT_LIMIT_SS, HEIGHT_RATIO);

    /**
     * The gap that an end of a tie keeps to its notehead, and to the end of a line that draws no
     * cautionary key signature (LilyPond note-head-gap).
     */
    static final double NOTE_HEAD_GAP_SS = 0.2;

    /**
     * The gap that an end of a tie keeps to the outer edge of a stem that it faces. LilyPond's {@code stem-gap}
     * is 0.35, from an extent of the stem that stands 0.015 inside that edge.
     */
    static final double STEM_GAP_SS = 0.335;

    /** From a staff line to an end of a tie, on the side of the arc (LilyPond tip-staff-line-clearance). */
    private static final double STAFF_LINE_CLEARANCE_SS = 0.225;
    /** The seat of a tie from a space, past the line at the edge of the space. */
    private static final double SEAT_PAST_SPACE_EDGE_SS = Staff.HALF_SPACE_SS + STAFF_LINE_CLEARANCE_SS;
    /** The seat of a tie from a line with its ends outside the staff, 1.5 staff positions in LilyPond. */
    private static final double LINE_SEAT_OUTSIDE_STAFF_SS = 0.75;
    /** The least gap between a staff line and the outer edge of an arc that stays short of the line. */
    private static final double OUTER_EDGE_LINE_CLEARANCE_SS = 0.125;
    /**
     * The ink height of a tie that is heightened over a staff line, whatever its width. It must stay above the
     * ink height that {@link #SHAPE} gives the widest tie, or a wide tie is lowered instead.
     */
    private static final double HEIGHTENED_INK_HEIGHT_SS = 0.88;

    /** Tie apex thickness measured in LilyPond, as a multiple of staff line thickness. */
    private static final double APEX_THICKNESS_RATIO = 5.0 / 3.0;
    /** The width of the round pen that outlines the lens of the tie, and is part of the thickness of the tie. */
    private static final double OUTLINE_THICKNESS_SS = 0.05;
    private static final double OUTLINE_HALF_WIDTH_SS = OUTLINE_THICKNESS_SS / 2;
    // LilyPond outlines the bezier sandwich with a round pen of line-thickness, which blunts the
    // otherwise-sharp cusps where the two curves meet.
    private static final BasicStroke OUTLINE_STROKE =
        new BasicStroke((float) OUTLINE_THICKNESS_SS, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    /**
     * The least width that a sideways offset of a note leaves the half of its broken tie. It must stay
     * below the width that spacing alone leaves on a line that fits, or no offset toward the open end is allowed.
     */
    static final double MIN_HALF_WIDTH_SS = 0.4;
    /**
     * How far the rise of each edge of the lens is from the rise of its center curve, solved so that the
     * painted apex, outline included, is {@link #APEX_THICKNESS_RATIO} staff line thicknesses.
     */
    private static final double MID_THICKNESS_SS =
        (APEX_THICKNESS_RATIO * EngravingConstants.LILYPOND_BASE_THICKNESS_SS - OUTLINE_THICKNESS_SS)
            / (2 * BezierBow.APEX_RISE_FRACTION);

    private final Line.TiePlacement placement;
    private final Direction side;
    private final BezierBow center;
    private final Shape ink;

    private TieLayout(Line.TiePlacement placement, Direction side, BezierBow center) {
        this.placement = placement;
        this.side = side;
        this.center = center;

        var lens = center.lensSs(MID_THICKNESS_SS);
        var area = new Area(lens);
        area.add(new Area(OUTLINE_STROKE.createStrokedShape(lens)));
        ink = area;
    }

    /**
     * @param columns at their final X
     * @return {@code null} when the two ends have no room between them, which happens only on a line that
     *     overflows the staff, and for the half of a broken tie whose note a {@link ColumnDisplacement}
     *     moves up to the bar at the end of the staff
     * @invariant neither the middle of the tie nor either end touches a staff line
     * @invariant each end that is on a note keeps {@value #NOTE_HEAD_GAP_SS} staff space from the part of
     *     the notehead that it attaches to, or more where the stem or the flag needs it
     * @invariant the tie crosses no stem and no flag of its notes: an end that faces a stem keeps
     *     {@value #STEM_GAP_SS} staff space from it, and an end that faces a flag keeps at least
     *     {@value #NOTE_HEAD_GAP_SS} staff space from it
     */
    static @Nullable TieLayout of(
        Line.TiePlacement placement, LineColumns columns, LineCrossingLimits crossingLimits) {

        var tie = placement.tie();
        var side = tie.arcDirection();
        var notePosition = tie.anchor().getStaffPosition();
        var seatSs = seatSs(placement);
        var baseYSs = notePosition.toSs() + side.ySign() * seatSs;

        // LilyPond puts an open end at Axis_group_interface::staff_extent of the break column
        // (tie-formatting-problem.cc set_column_chord_outline). That is the extent of the clef and the
        // key signature, and not of the staff symbol, so a half that enters a line starts after the
        // header there too.
        var startXSs = placement.holdsAnchor()
            ? attachedXSs(placement, columns.require(tie.anchor()), SpanEnd.LEFT)
            : crossingLimits.entryXSs();
        var endXSs = placement.holdsEnd()
            ? attachedXSs(placement, columns.require(tie.end()), SpanEnd.RIGHT)
            : crossingLimits.exitXSs();

        if (endXSs <= startXSs) {
            return null;
        }

        // The height of a half comes from its own width and not from the width of the whole tie, as in
        // LilyPond (tie-configuration.cc get_untransformed_bezier), so the two halves can differ in height.
        var natural = BezierBow.shapedBy(new BezierBow.Baseline(startXSs, endXSs, baseYSs), SHAPE);
        var heightSs = lineAvoidedHeightSs(natural, side);
        var center = natural.withRiseSs(side.ySign() * heightSs);

        if (LogUtils.isTracingTies(LOG)) {
            // LilyPond position convention (positive = up) for direct ground-truth comparison:
            // LilyPond ss is positive-up, SongScribe ss is positive-down, so negate and ×2.
            LOG.debug(
                "tie notePos={} side={} seatSs={} width={} endpointPos={} apexPos={} heightSs={}"
                    + " openEdge={}",
                notePosition, side, seatSs, center.widthSs(),
                -2 * baseYSs, -2 * (baseYSs + BezierBow.APEX_RISE_FRACTION * center.riseSs()), heightSs,
                placement.openEdge());
        }

        return new TieLayout(placement, side, center);
    }

    /**
     * @param placement    a half that leaves the line
     * @param anchorColumn the column of the note that the half starts on
     * @return the farthest right that the column can stand for {@link #of}, given the same limits, to draw the
     *     half at least {@value #MIN_HALF_WIDTH_SS} staff space wide; it is left of where the column stands when
     *     the half has less room there
     */
    static double maxAnchorXSs(
        Line.TiePlacement placement, ElementColumn anchorColumn, LineCrossingLimits crossingLimits) {
        var startXSs = attachedXSs(placement, anchorColumn, SpanEnd.LEFT);

        return anchorColumn.getXSs() + crossingLimits.exitXSs() - MIN_HALF_WIDTH_SS - startXSs;
    }

    /**
     * @param placement a half that enters the line
     * @param endColumn the column of the note that the half ends on
     * @return the farthest left that the column can stand for {@link #of}, given the same limits, to draw the
     *     half at least {@value #MIN_HALF_WIDTH_SS} staff space wide; it is right of where the column stands
     *     when the half has less room there
     */
    static double minEndXSs(
        Line.TiePlacement placement, ElementColumn endColumn, LineCrossingLimits crossingLimits) {
        var endXSs = attachedXSs(placement, endColumn, SpanEnd.RIGHT);

        return endColumn.getXSs() + crossingLimits.entryXSs() + MIN_HALF_WIDTH_SS - endXSs;
    }

    public Line.TiePlacement placement() {
        return placement;
    }

    /** The side of the tied notes that the tie is on. */
    public Direction side() {
        return side;
    }

    /** The edge of the tie on the side away from the notes, without the outline that {@link #inkSs()} adds. */
    public BezierBow outerCurve() {
        return center.withRiseShiftedBy(side.ySign() * MID_THICKNESS_SS);
    }

    /**
     * All the painted ink of the tie, to fill. Its outline does not cross itself. Every call returns the same
     * object, so do not change it.
     */
    public Shape inkSs() {
        return ink;
    }

    /** The part of a notehead that an endpoint of a tie attaches to. */
    private enum Attachment {
        FACING_EDGE,
        CENTER;

        /**
         * LilyPond samples the chord skyline at the height of the seat (get_attachment), so an end leaves
         * the edge of the notehead for its center where the seat clears the head box.
         */
        private static Attachment at(double seatSs) {
            return seatSs > Staff.HALF_SPACE_SS ? CENTER : FACING_EDGE;
        }
    }

    /** @param end the end of the tie that attaches to the note of {@code column} */
    private static double attachedXSs(Line.TiePlacement placement, ElementColumn column, SpanEnd end) {
        var attachment = Attachment.at(seatSs(placement));
        var edgeOffsetSs = attachment == Attachment.CENTER ? 0 : column.getNoteheadWidthSs() / 2;
        var inwardOffsetSs = Math.max(
            edgeOffsetSs + NOTE_HEAD_GAP_SS, stemClearanceSs(placement.tie(), column, end));

        return column.getNoteheadCenterXSs() + end.inwardSign() * inwardOffsetSs;
    }

    /**
     * @return the least distance from the center of the notehead to the end of the tie at which the tie clears
     *     the stem and the flag of the note; 0 when neither is in its way
     */
    private static double stemClearanceSs(Tie tie, ElementColumn column, SpanEnd end) {
        var side = tie.arcDirection();

        if (column.stemDirection() != side) {
            return 0;
        }

        // A stem that points up stands at the right edge of the notehead, and one that points down at the
        // left edge.
        var stemFacesTie = switch (end) {
            case LEFT -> side.isUp();
            case RIGHT -> !side.isUp();
        };
        var stemReachSs = stemFacesTie ? column.getNoteheadWidthSs() / 2 + STEM_GAP_SS : 0;

        // A flag is on the right of its stem, whichever way the stem points.
        if (end == SpanEnd.RIGHT) {
            return stemReachSs;
        }

        var flagBoundsSs = StemGeometry.flagBBoxLocalSs(tie.anchor(), column.beaming());

        if (flagBoundsSs == null) {
            return stemReachSs;
        }

        var flagRightXSs = column.getXSs() + flagBoundsSs.rightSs();

        return Math.max(stemReachSs, flagRightXSs - column.getNoteheadCenterXSs() + NOTE_HEAD_GAP_SS);
    }

    /** @return the distance from the center of the tied notes to the ends of the tie, on the side of the arc */
    private static double seatSs(Line.TiePlacement placement) {
        var tie = placement.tie();
        var anchorNote = tie.anchor();
        var side = tie.arcDirection();
        var notePosition = anchorNote.getStaffPosition();

        // The dot belongs to the anchor, so a half that enters from the left edge passes over none.
        if (placement.holdsAnchor() && seatRowHasDot(anchorNote, side)) {
            // The tie is above the dot. Every line up to the top staff line is drawn there: below the staff, the
            // note has a ledger line at each of them.
            var edgeRowSp = DotGeometry.dotRowSp(notePosition) + side.ySign();
            var edgeIsDrawn = edgeRowSp >= -StaffPosition.OUTERMOST_STAFF_LINE_SP;

            // LilyPond leaves the ends on the line in some of these cases. That is a defect there, so do not copy it.
            return Staff.HALF_SPACE_SS + (edgeIsDrawn ? SEAT_PAST_SPACE_EDGE_SS : Staff.HALF_SPACE_SS);
        }

        if (tie.hasOpposedStems() && notePosition.isBeyondStaff()) {
            return Staff.HALF_SPACE_SS;
        }

        var nextRowSp = notePosition.value() + side.ySign();
        var nextRowIsInStaff = Math.abs(nextRowSp) <= StaffPosition.OUTERMOST_STAFF_LINE_SP;

        if (notePosition.isOnLine()) {
            return nextRowIsInStaff ? STAFF_LINE_CLEARANCE_SS : LINE_SEAT_OUTSIDE_STAFF_SS;
        }

        // Toward an outer staff line from the space inside it, LilyPond leaves the ends on the line. That is a
        // defect there, so do not copy it. The ends that stay level with a ledger line are correct, as there.
        return nextRowIsInStaff ? SEAT_PAST_SPACE_EDGE_SS : Staff.HALF_SPACE_SS;
    }

    private static boolean seatRowHasDot(NoteElement anchorNote, Direction side) {
        if (anchorNote.dots() == Dots.NONE) {
            return false;
        }

        var notePosition = anchorNote.getStaffPosition();

        // LilyPond's position_ += dir. The two rows meet only for an upward arc from a note on a line, whose
        // dot moves up into the space.
        var seatRowSp = notePosition.value() + side.ySign();

        return DotGeometry.dotRowSp(notePosition) == seatRowSp;
    }

    /**
     * @param natural a bow with a positive rise
     * @param side    the side of its baseline that the arc is drawn on
     * @return how far from the baseline the control points of the center curve go for the arc to clear the
     *     nearest staff line
     */
    private static double lineAvoidedHeightSs(BezierBow natural, Direction side) {
        var baseYSs = natural.baseYSs();
        var naturalHeightSs = natural.riseSs();

        // Staff lines stand at whole staff spaces from the middle line.
        var apexOutwardSs = BezierBow.APEX_RISE_FRACTION * naturalHeightSs;
        var apexMidYSs = baseYSs + side.ySign() * apexOutwardSs;
        var nearestLineYSs = (double) Math.round(apexMidYSs);

        if (Math.abs(nearestLineYSs) > Staff.STAFF_HALF_SS) {
            return naturalHeightSs;
        }

        var lineDistSs = side.ySign() * (nearestLineYSs - baseYSs);
        var isBehindTheArc = lineDistSs < 0;

        if (isBehindTheArc) {
            return naturalHeightSs;
        }

        if (apexOutwardSs <= lineDistSs) {
            return Math.min(
                naturalHeightSs, heightForOuterEdgeDistSs(lineDistSs - OUTER_EDGE_LINE_CLEARANCE_SS));
        }

        // The ink height runs from the round cap of an end, half the outline on the note side of the baseline,
        // to the outline at the apex. So the outer edge reaches the ink height less that half.
        return heightForOuterEdgeDistSs(HEIGHTENED_INK_HEIGHT_SS - OUTLINE_HALF_WIDTH_SS);
    }

    private static double heightForOuterEdgeDistSs(double outerEdgeDistSs) {
        return (outerEdgeDistSs - OUTLINE_HALF_WIDTH_SS) / BezierBow.APEX_RISE_FRACTION - MID_THICKNESS_SS;
    }
}
