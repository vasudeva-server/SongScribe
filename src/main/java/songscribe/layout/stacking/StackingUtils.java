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

package songscribe.layout.stacking;

import songscribe.dom.Direction;
import songscribe.dom.Key;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.layout.Footprint;
import songscribe.layout.StaffExtents;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * The staff geometry, the functions of a staff position and the reservations of ink that all stacking
 * delegates share.
 */
public final class StackingUtils {

    private static final double NOTE_HEAD_HEIGHT_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.NOTEHEAD_BLACK).heightSs();

    static final double NOTE_HEAD_RADIUS_SS = NOTE_HEAD_HEIGHT_SS / 2.0;

    // Staff position of the top staff line (F5); positions <= this are at or above the staff
    static final StaffPosition TOP_STAFF_LINE_POSITION =
        new StaffPosition(-StaffPosition.OUTERMOST_STAFF_LINE_SP);

    // Y coordinate of the top staff line in the middleLineY=0 coordinate system
    static final double STAFF_TOP_Y_SS = TOP_STAFF_LINE_POSITION.toSs();

    // Staff position of the bottom staff line (E4); positions >= this are at or below the staff
    static final StaffPosition BOTTOM_STAFF_LINE_POSITION =
        new StaffPosition(StaffPosition.OUTERMOST_STAFF_LINE_SP);

    // Y coordinate of the bottom staff line in the middleLineY=0 coordinate system
    static final double STAFF_BOT_Y_SS = BOTTOM_STAFF_LINE_POSITION.toSs();

    // The outer ink edges of the outer staff lines: the top edge of the top line (above the staff)
    // and the bottom edge of the bottom line (below it). These, not the centerlines, are what an
    // element pads against when the staff is its outward clamp.
    public static final double STAFF_TOP_INK_Y_SS =
        STAFF_TOP_Y_SS - EngravingConstants.STAFF_LINE_HALF_THICKNESS_SS;
    public static final double STAFF_BOT_INK_Y_SS =
        STAFF_BOT_Y_SS + EngravingConstants.STAFF_LINE_HALF_THICKNESS_SS;

    // Horizontal collision margin for structural/system elements (collapses between adjacent elements)
    static final double STRUCTURAL_HORIZONTAL_MARGIN_SS = 0.75; // 6px

    // Horizontal collision margin for scripts (staccato, accent, fermata, trill). Scripts sit within
    // a note's own horizontal neighborhood, so they take a far tighter horizon than structural
    // elements: widening a script's footprint by the structural margin would make it collide with a
    // tie arc, an accidental, or a neighboring note that it does not physically overlap.
    public static final double SCRIPT_HORIZON_PADDING_SS = 0.1; // LilyPond define-grobs.scm Script horizon-padding

    // Distance from the note center to the staccato dot when the note sits on an interior
    // staff line (a line other than the top or bottom one) — clears the line itself.
    static final double STACCATO_ON_LINE_DISTANCE_SS = 1.5;

    // Distance from the note center to the staccato dot when the note sits in a space
    // between staff lines (including the top and bottom spaces).
    static final double STACCATO_BETWEEN_LINES_DISTANCE_SS = 1.0;

    // LilyPond quantize-position zone: the staff plus one staff-position beyond each outer line
    // (LilyPond side-position-interface.cc aligned_side: staff_span.widen(1)). A staccato whose
    // center falls within this band is snapped to a space; beyond it, the dot keeps its raw padded
    // position. In staff-space units, |center| <= this value.
    static final double STACCATO_QUANTIZE_ZONE_SS =
        Staff.STAFF_HALF_SS + Staff.HALF_SPACE_SS;

    private StackingUtils() {
    }

    /** @param boundsSs absolute on the line, its Y from the middle staff line */
    static void reserveInk(StaffExtents extents, BBox boundsSs) {
        var footprint = new Footprint(boundsSs.leftSs(), boundsSs.widthSs());
        extents.ySet(Direction.UP, footprint, boundsSs.topSs());
        extents.ySet(Direction.DOWN, footprint, boundsSs.bottomSs());
    }

    /**
     * Each sign takes its own footprint, so that a high sign does not push up a mark over a low one.
     *
     * @param leftXSs where the left edge of {@code run} is drawn, absolute on the line
     */
    static void reserveSignatureRun(StaffExtents extents, Key.AccidentalRun run, double leftXSs) {
        for (var accidental : run.accidentals()) {
            reserveInk(extents, accidental.inkBoundsSs().translateXSs(leftXSs));
        }
    }

    public static double anchorCeilingSs(StaffPosition staffPosition) {
        if (staffPosition.value() > TOP_STAFF_LINE_POSITION.value()) {
            return STAFF_TOP_Y_SS;
        }

        return staffPosition.toSs() - NOTE_HEAD_RADIUS_SS;
    }

    public static double anchorFloorSs(StaffPosition staffPosition) {
        if (staffPosition.value() < BOTTOM_STAFF_LINE_POSITION.value()) {
            return STAFF_BOT_Y_SS;
        }

        return staffPosition.toSs() + NOTE_HEAD_RADIUS_SS;
    }

    /**
     * Unlike {@link #anchorCeilingSs}, notes within the staff do not anchor at a fixed staff
     * line: the distance from the note center is {@link #STACCATO_ON_LINE_DISTANCE_SS} on a
     * line and {@link #STACCATO_BETWEEN_LINES_DISTANCE_SS} in a space.
     */
    public static double staccatoAnchorCeilingSs(StaffPosition staffPosition) {
        if (staffPosition.value() <= TOP_STAFF_LINE_POSITION.value()) {
            return anchorCeilingSs(staffPosition);
        }

        return staffPosition.toSs() - staccatoDistanceSs(staffPosition);
    }

    public static double staccatoAnchorFloorSs(StaffPosition staffPosition) {
        if (staffPosition.value() >= BOTTOM_STAFF_LINE_POSITION.value()) {
            return anchorFloorSs(staffPosition);
        }

        return staffPosition.toSs() + staccatoDistanceSs(staffPosition);
    }

    private static double staccatoDistanceSs(StaffPosition staffPosition) {
        return staffPosition.isOnLine()
            ? STACCATO_ON_LINE_DISTANCE_SS
            : STACCATO_BETWEEN_LINES_DISTANCE_SS;
    }
}
