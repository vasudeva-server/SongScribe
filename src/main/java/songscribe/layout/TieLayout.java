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

import java.awt.Shape;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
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

    private static final BezierBow.SlurShape SHAPE = new BezierBow.SlurShape(1.1, 0.333, 1.0 / 3.1);

    /** LilyPond Tie note-head-gap: pulls both endpoints toward the span center, not a per-edge offset. */
    static final double NOTE_HEAD_GAP_SS = 0.2;
    /**
     * Extra outward push of both endpoints when the tie's seat row coincides with the left note's
     * displaced augmentation-dot row, so the tie clears the dot (LilyPond {@code generate_configuration}).
     */
    private static final double DOT_ROW_NUDGE_SS = 0.25;

    /** Distance a tie endpoint clears a staff line by, in the arc direction (LilyPond tip-staff-line-clearance). */
    private static final double STAFF_LINE_CLEARANCE_SS = 0.225;
    /**
     * Tie seat for a note on an <em>outer</em> staff line, in the arc direction: LilyPond seats
     * these a full 1.5 staff-positions out. Inner-line notes stay at
     * {@link #STAFF_LINE_CLEARANCE_SS}.
     */
    private static final double OUTER_STAFF_LINE_SEAT_SS = 0.75;
    /** An arc fitting below a line keeps its natural height while its outer edge stays this far below it. */
    private static final double OUTER_EDGE_LINE_CLEARANCE_SS = 0.125;
    /** Fixed ink height of a tie heightened over a staff line. */
    private static final double HEIGHTENED_INK_HEIGHT_SS = 0.88;

    /** Tie apex thickness measured in LilyPond, as a multiple of staff line thickness. */
    private static final double APEX_THICKNESS_RATIO = 5.0 / 3.0;
    /** The width of the round pen that outlines {@link #lensSs()}, and is part of the thickness of the tie. */
    public static final double OUTLINE_THICKNESS_SS = 0.05;
    private static final double OUTLINE_HALF_WIDTH_SS = OUTLINE_THICKNESS_SS / 2;
    /**
     * The least width that a sideways offset of a note leaves the half of its broken tie. It must stay
     * below the width that spacing alone leaves on a line that fits, or no offset toward the open end is allowed.
     */
    private static final double MIN_HALF_WIDTH_SS = 0.5;
    /**
     * Tie lens midpoint half-thickness, solved so the rendered apex thickness equals LilyPond's
     * measured {@link #APEX_THICKNESS_RATIO} × staff line thickness.
     */
    private static final double MID_THICKNESS_SS =
        (APEX_THICKNESS_RATIO * EngravingConstants.LILYPOND_BASE_THICKNESS_SS - OUTLINE_THICKNESS_SS)
            / (2 * BezierBow.APEX_RISE_FRACTION);

    private final Line.TiePlacement placement;
    private final BezierBow center;

    private TieLayout(Line.TiePlacement placement, BezierBow center) {
        this.placement = placement;
        this.center = center;
    }

    /**
     * @param columns at their final X
     * @return {@code null} when the two ends have no room between them, which happens only on a line that
     *     overflows the staff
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
        var attachment = Attachment.at(seatSs);
        var startXSs = placement.holdsAnchor()
            ? attachedXSs(columns.require(tie.anchor()), SpanEnd.LEFT, attachment)
            : crossingLimits.entryXSs();
        var endXSs = placement.holdsEnd()
            ? attachedXSs(columns.require(tie.end()), SpanEnd.RIGHT, attachment)
            : crossingLimits.exitXSs();

        if (endXSs <= startXSs) {
            return null;
        }

        // The height of a half comes from its own width and not from the width of the whole tie, as in
        // LilyPond (tie-configuration.cc get_untransformed_bezier), so the two halves can differ in height.
        var natural = BezierBow.slur(new BezierBow.Baseline(startXSs, endXSs, baseYSs), SHAPE);
        var heightSs = lineAvoidedHeightSs(natural, side);
        var center = natural.withRiseSs(side.ySign() * heightSs);

        if (LogUtils.isTracingTies(LOG)) {
            // LilyPond position convention (positive = up) for direct ground-truth comparison:
            // LilyPond ss is positive-up, SongScribe ss is positive-down, so negate and ×2.
            LOG.debug(
                "tie notePos={} side={} seatSs={} width={} endpointPos={} apexPos={} heightSs={}"
                    + " openEdge={}",
                notePosition, side, seatSs, center.widthSs(),
                -2 * baseYSs, -2 * (baseYSs + center.riseSs()), heightSs, placement.openEdge());
        }

        return new TieLayout(placement, center);
    }

    /**
     * @param placement    a half that leaves the line
     * @param anchorColumn the column of the note that the half starts on
     * @return the farthest right that the column can stand with enough room for the half
     */
    static double maxAnchorXSs(
        Line.TiePlacement placement, ElementColumn anchorColumn, LineCrossingLimits crossingLimits) {
        var startXSs = attachedXSs(anchorColumn, SpanEnd.LEFT, Attachment.at(seatSs(placement)));

        return anchorColumn.getXSs() + crossingLimits.exitXSs() - MIN_HALF_WIDTH_SS - startXSs;
    }

    /**
     * @param placement a half that enters the line
     * @param endColumn the column of the note that the half ends on
     * @return the farthest left that the column can stand with enough room for the half
     */
    static double minEndXSs(
        Line.TiePlacement placement, ElementColumn endColumn, LineCrossingLimits crossingLimits) {
        var endXSs = attachedXSs(endColumn, SpanEnd.RIGHT, Attachment.at(seatSs(placement)));

        return endColumn.getXSs() + crossingLimits.entryXSs() + MIN_HALF_WIDTH_SS - endXSs;
    }

    public Line.TiePlacement placement() {
        return placement;
    }

    public double startXSs() {
        return center.startXSs();
    }

    public double endXSs() {
        return center.endXSs();
    }

    /** The edge of {@link #lensSs()} on the side away from the notes, without the outline. */
    public BezierBow outerCurve() {
        return center.withRiseShiftedBy(outwardThicknessSs());
    }

    /** The ink of the tie, to fill and to outline with a round pen {@link #OUTLINE_THICKNESS_SS} wide. */
    public Shape lensSs() {
        return center.lensSs(outwardThicknessSs());
    }

    private double outwardThicknessSs() {
        return placement.tie().arcDirection().ySign() * MID_THICKNESS_SS;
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
    private static double attachedXSs(ElementColumn column, SpanEnd end, Attachment attachment) {
        var noteheadWidthSs = column.getElement().getType().getElementWidthSs();
        var centerXSs = column.getXSs() + noteheadWidthSs / 2;
        var edgeOffsetSs = attachment == Attachment.CENTER ? 0 : noteheadWidthSs / 2;
        var inwardOffsetSs = edgeOffsetSs + NOTE_HEAD_GAP_SS;

        return switch (end) {
            case LEFT -> centerXSs + inwardOffsetSs;
            case RIGHT -> centerXSs - inwardOffsetSs;
        };
    }

    /**
     * LilyPond leaves the endpoints on the outer staff line for a note in the space just inside
     * it. That is a defect there; do not reproduce it. Ties in chords, and collisions with other
     * ties, accidentals or stems, are not modeled.
     *
     * @return the distance from the tied notes' shared center to the tie endpoints, in the arc
     *     direction
     */
    private static double seatSs(Line.TiePlacement placement) {
        var tie = placement.tie();
        var anchorNote = tie.anchor();
        var side = tie.arcDirection();

        // The dot belongs to the anchor, so a half that enters from the left edge passes over none.
        if (placement.holdsAnchor() && seatRowHasDot(anchorNote, side)) {
            return Staff.HALF_SPACE_SS + DOT_ROW_NUDGE_SS;
        }

        var notePosition = anchorNote.getStaffPosition();

        if (tie.hasOpposedStems() && notePosition.isBeyondStaff()) {
            return Staff.HALF_SPACE_SS;
        }

        if (notePosition.isOnLine()) {
            // Outer staff lines and ledger lines seat outside the staff (centered outside the
            // notehead); inner lines tuck into the adjacent space.
            var seatsOutside = notePosition.isOuterStaffLine() || notePosition.isBeyondStaff();

            return seatsOutside ? OUTER_STAFF_LINE_SEAT_SS : STAFF_LINE_CLEARANCE_SS;
        }

        // A space note seats at the head-box edge; push past the edge row when it is a staff line.
        // notePosition is off-line, so it is never MIN or MAX (both are on-line), and the
        // adjacent row stays on the grid.
        var edgeRow = new StaffPosition(notePosition.value() + side.ySign());

        if (edgeRow.isStaffLine()) {
            return Staff.HALF_SPACE_SS + STAFF_LINE_CLEARANCE_SS;
        }

        return Staff.HALF_SPACE_SS;
    }

    /**
     * Only a dotted note sitting on a staff line qualifies: its dot is displaced one half-space up
     * into the space an upward arc seats in.
     *
     * @param note the left (anchor) note of the tie
     */
    private static boolean seatRowHasDot(NoteElement note, Direction side) {
        if (note.dots() == Dots.NONE) {
            return false;
        }

        var notePosition = note.getStaffPosition();

        // Seat row = note row + one half-space in the arc direction (LilyPond position_ += dir).
        // It meets the dot row only for an upward arc into the space the dot of a note on a line
        // moves to.
        var seatRowSp = notePosition.value() + side.ySign();

        return DotGeometry.dotRowSp(notePosition) == seatRowSp;
    }

    /**
     * Adjusts the arc height so its body clears the nearest staff line; the endpoints are fixed.
     * An arc whose apex sits below the line stays under it, flattened only if its outer edge would
     * come within {@link #OUTER_EDGE_LINE_CLEARANCE_SS} of the line. An arc whose apex pokes
     * through is heightened up and over it, to a fixed {@link #HEIGHTENED_INK_HEIGHT_SS}
     * independent of tie width.
     *
     * @param natural a bow with a positive rise
     * @param side    the side of its baseline that the arc is drawn on
     */
    private static double lineAvoidedHeightSs(BezierBow natural, Direction side) {
        var baseYSs = natural.baseYSs();
        var naturalHeightSs = natural.riseSs();

        // The staff line nearest the natural apex centerline; only a real (in-staff) line constrains.
        var apexOutwardSs = BezierBow.APEX_RISE_FRACTION * naturalHeightSs;
        var apexMidYSs = baseYSs + side.ySign() * apexOutwardSs;
        var nearestLineYSs = (double) Math.round(apexMidYSs);

        if (Math.abs(nearestLineYSs) > Staff.STAFF_HALF_SS) {
            return naturalHeightSs;
        }

        var lineDistSs = side.ySign() * (nearestLineYSs - baseYSs);

        // Natural apex sits below the line: keep the arc under it, flattening only when its outer edge
        // would intrude on the small edge trigger. If even a flat arc cannot clear below, fall through
        // and lift it over.
        if (apexOutwardSs <= lineDistSs) {
            var maxOuterEdgeDistSs = lineDistSs - OUTER_EDGE_LINE_CLEARANCE_SS;

            if (outerEdgeDistSs(naturalHeightSs) <= maxOuterEdgeDistSs) {
                return naturalHeightSs;
            }

            var flattenedHeightSs = heightForOuterEdgeDistSs(maxOuterEdgeDistSs);

            if (flattenedHeightSs > 0) {
                return flattenedHeightSs;
            }
        }

        // Natural apex pokes through the line (or cannot clear below): heighten so the stroked arc stands
        // a fixed ink height tall — from the endpoint stroke cap (half the outline below the anchor) to the
        // top of the apex stroke — a stable height independent of tie width; never shrink an already-taller
        // natural arc. The outer edge above the anchor must therefore reach the ink height less that cap.
        return Math.max(
            naturalHeightSs, heightForOuterEdgeDistSs(HEIGHTENED_INK_HEIGHT_SS - OUTLINE_HALF_WIDTH_SS));
    }

    private static double outerEdgeDistSs(double heightSs) {
        return BezierBow.APEX_RISE_FRACTION * (heightSs + MID_THICKNESS_SS) + OUTLINE_HALF_WIDTH_SS;
    }

    private static double heightForOuterEdgeDistSs(double outerEdgeDistSs) {
        return (outerEdgeDistSs - OUTLINE_HALF_WIDTH_SS) / BezierBow.APEX_RISE_FRACTION - MID_THICKNESS_SS;
    }
}
