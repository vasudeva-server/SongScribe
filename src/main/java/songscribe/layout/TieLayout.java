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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Dots;
import songscribe.dom.ElementType;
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

    /** LilyPond {@code slur_shape} {@code h_inf}. */
    private static final double HEIGHT_LIMIT_SS = 1.1;
    /** LilyPond {@code slur_shape} {@code r_0}. */
    private static final double HEIGHT_RATIO = 0.333;
    /** LilyPond {@code slur_shape} {@code max_fraction}. */
    private static final double MAX_INDENT_FRACTION = 1.0 / 3.1;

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

    /** @param columns at their final X */
    static TieLayout of(Line.TiePlacement placement, LineColumns columns, LineCrossingLimits crossingLimits) {
        var tie = placement.tie();

        // Both halves of a broken tie get the same sign, because arcSign() reads the two notes of the
        // tie and not the columns of this line. LilyPond reaches across the break for the head that a
        // half does not have (tie.cc get_default_dir).
        var arcSign = tie.arcSign();

        var notePosition = tie.anchor().getStaffPosition();
        var seatSs = seatSs(placement);
        var baseYSs = notePosition.toSs() + arcSign * seatSs;

        // LilyPond samples the chord skyline at the height of the seat (get_attachment), so an end leaves
        // the edge of the notehead for its center where the seat clears the head box.
        //
        // LilyPond puts an open end at Axis_group_interface::staff_extent of the break column
        // (tie-formatting-problem.cc set_column_chord_outline). That is the extent of the clef and the
        // key signature, and not of the staff symbol, so a half that enters a line starts after the
        // header there too.
        var attachment = seatSs > Staff.HALF_SPACE_SS ? Attachment.CENTER : Attachment.FACING_EDGE;
        var startXSs = placement.holdsAnchor()
            ? attachedStartXSs(columns.require(tie.anchor()), attachment)
            : crossingLimits.entryXSs();
        var endXSs = placement.holdsEnd()
            ? attachedEndXSs(columns.require(tie.end()), attachment)
            : crossingLimits.exitXSs();

        var widthSs = endXSs - startXSs;
        var indentSs = BezierBow.indent(widthSs, HEIGHT_LIMIT_SS, MAX_INDENT_FRACTION);

        // The height of a half comes from its own width and not from the width of the whole tie, as in
        // LilyPond (tie-configuration.cc get_untransformed_bezier), so the two halves can differ in height.
        var heightSs = lineAvoidedHeightSs(
            baseYSs, arcSign, BezierBow.height(widthSs, HEIGHT_RATIO, HEIGHT_LIMIT_SS));
        var center = new BezierBow(startXSs, endXSs, baseYSs, indentSs, arcSign * heightSs);

        if (LogUtils.isTracingTies(LOG)) {
            // LilyPond position convention (positive = up) for direct ground-truth comparison:
            // LilyPond ss is positive-up, SongScribe ss is positive-down, so negate and ×2.
            LOG.debug(
                "tie notePos={} arcSign={} seatSs={} width={} endpointPos={} apexPos={} heightSs={}"
                    + " openEdge={}",
                notePosition, arcSign, seatSs, widthSs,
                -2 * baseYSs, -2 * (baseYSs + center.riseSs()), heightSs, placement.openEdge());
        }

        return new TieLayout(placement, center);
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
        return placement.tie().arcSign() * MID_THICKNESS_SS;
    }

    /** The part of a notehead that an endpoint of a tie attaches to. */
    private enum Attachment {
        FACING_EDGE,
        CENTER
    }

    private static double attachedStartXSs(ElementColumn column, Attachment attachment) {
        return attachedXSs(column.getXSs(), 1, attachment, column.getElement().getType());
    }

    private static double attachedEndXSs(ElementColumn column, Attachment attachment) {
        return attachedXSs(column.getXSs(), -1, attachment, column.getElement().getType());
    }

    /** @param dir +1 for the left endpoint (tie extends rightward), -1 for the right endpoint */
    private static double attachedXSs(
        double noteLeftXSs, int dir, Attachment attachment, ElementType noteType) {
        var noteheadWidthSs = noteType.getElementWidthSs();
        var centerXSs = noteLeftXSs + noteheadWidthSs / 2;
        var facingEdgeXSs = centerXSs + dir * noteheadWidthSs / 2;
        var skylineXSs = attachment == Attachment.CENTER ? centerXSs : facingEdgeXSs;

        return skylineXSs + dir * NOTE_HEAD_GAP_SS;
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
        var arcSign = tie.arcSign();

        // The dot belongs to the anchor, so a half that enters from the left edge passes over none.
        if (placement.holdsAnchor() && seatRowHasDot(anchorNote, arcSign)) {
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
        var edgeRow = new StaffPosition(notePosition.value() + arcSign);

        if (edgeRow.isStaffLine()) {
            return Staff.HALF_SPACE_SS + STAFF_LINE_CLEARANCE_SS;
        }

        return Staff.HALF_SPACE_SS;
    }

    /**
     * Only a dotted note sitting on a staff line qualifies: its dot is displaced one half-space up
     * into the space an upward arc seats in.
     *
     * @param note    the left (anchor) note of the tie
     * @param arcSign +1 when the arc bulges downward, -1 upward
     */
    private static boolean seatRowHasDot(NoteElement note, int arcSign) {
        if (note.dots() == Dots.NONE) {
            return false;
        }

        var notePosition = note.getStaffPosition();

        // Seat row = note row + one half-space in the arc direction (LilyPond position_ += dir).
        // It meets the dot row only for an upward arc into the space the dot of a note on a line
        // moves to.
        var seatRowSp = notePosition.value() + arcSign;

        return DotGeometry.dotRowSp(notePosition) == seatRowSp;
    }

    /**
     * Adjusts the arc height so its body clears the nearest staff line; the endpoints are fixed.
     * An arc whose apex sits below the line stays under it, flattened only if its outer edge would
     * come within {@link #OUTER_EDGE_LINE_CLEARANCE_SS} of the line. An arc whose apex pokes
     * through is heightened up and over it, to a fixed {@link #HEIGHTENED_INK_HEIGHT_SS}
     * independent of tie width.
     *
     * @param arcSign +1 when the arc bulges downward, -1 upward
     */
    private static double lineAvoidedHeightSs(double baseYSs, int arcSign, double naturalHeightSs) {
        var halfStrokeSs = OUTLINE_THICKNESS_SS / 2;

        // The staff line nearest the natural apex centerline; only a real (in-staff) line constrains.
        var apexOutwardSs = BezierBow.APEX_RISE_FRACTION * naturalHeightSs;
        var apexMidYSs = baseYSs + arcSign * apexOutwardSs;
        var nearestLineYSs = (double) Math.round(apexMidYSs);

        if (Math.abs(nearestLineYSs) > Staff.STAFF_HALF_SS) {
            return naturalHeightSs;
        }

        var lineDistSs = arcSign * (nearestLineYSs - baseYSs);

        // Natural apex sits below the line: keep the arc under it, flattening only when its outer edge
        // would intrude on the small edge trigger. If even a flat arc cannot clear below, fall through
        // and lift it over.
        if (apexOutwardSs <= lineDistSs) {
            if (outerEdgeDistSs(naturalHeightSs, halfStrokeSs) <= lineDistSs - OUTER_EDGE_LINE_CLEARANCE_SS) {
                return naturalHeightSs;
            }

            var flattenedHeightSs =
                heightForOuterEdgeDistSs(lineDistSs - OUTER_EDGE_LINE_CLEARANCE_SS, halfStrokeSs);

            if (flattenedHeightSs > 0) {
                return flattenedHeightSs;
            }
        }

        // Natural apex pokes through the line (or cannot clear below): heighten so the stroked arc stands
        // a fixed ink height tall — from the endpoint stroke cap (halfStroke below the anchor) to the top
        // of the apex stroke — a stable height independent of tie width; never shrink an already-taller
        // natural arc. The outer edge above the anchor must therefore reach the ink height less that cap.
        return Math.max(
            naturalHeightSs,
            heightForOuterEdgeDistSs(HEIGHTENED_INK_HEIGHT_SS - halfStrokeSs, halfStrokeSs));
    }

    private static double outerEdgeDistSs(double heightSs, double halfStrokeSs) {
        return BezierBow.APEX_RISE_FRACTION * (heightSs + MID_THICKNESS_SS) + halfStrokeSs;
    }

    private static double heightForOuterEdgeDistSs(double outerEdgeDistSs, double halfStrokeSs) {
        return (outerEdgeDistSs - halfStrokeSs) / BezierBow.APEX_RISE_FRACTION - MID_THICKNESS_SS;
    }
}
