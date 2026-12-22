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
import songscribe.dom.IntrinsicHeight;
import songscribe.dom.OffsetMark;
import songscribe.engraving.Staff;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.Footprint;
import songscribe.layout.LayoutResult;
import songscribe.layout.MarkRegions;
import songscribe.layout.StaffExtents;

import static songscribe.layout.stacking.StackingUtils.BOTTOM_STAFF_LINE_POSITION;
import static songscribe.layout.stacking.StackingUtils.STACCATO_QUANTIZE_ZONE_SS;
import static songscribe.layout.stacking.StackingUtils.STAFF_BOT_INK_Y_SS;
import static songscribe.layout.stacking.StackingUtils.STAFF_TOP_INK_Y_SS;
import static songscribe.layout.stacking.StackingUtils.STRUCTURAL_HORIZONTAL_MARGIN_SS;
import static songscribe.layout.stacking.StackingUtils.TOP_STAFF_LINE_POSITION;
import static songscribe.layout.stacking.StackingUtils.anchorCeilingSs;
import static songscribe.layout.stacking.StackingUtils.anchorFloorSs;
import static songscribe.layout.stacking.StackingUtils.staccatoAnchorCeilingSs;
import static songscribe.layout.stacking.StackingUtils.staccatoAnchorFloorSs;

/**
 * One {@link StaffExtents} layer and the decoration table its placements are recorded into, with
 * the collision-aware placement methods. Every placement method reserves its footprint in
 * {@link #extents()} and records its {@link LayoutResult.DecorationLayout.Plain}, except
 * {@link #stackAboveWithRegions} and {@link #reserveAtAnchor}, which reserve but return their
 * placement for the caller to wrap and record.
 * <p>
 * Reserve-edge / return convention, shared by every placing method: the reservation is written at
 * the element's outer edge (its top above the staff, its bottom below), so a neighboring tier adds
 * its own margin. The value returned is that outer Y.
 */
final class StackingLayer {

    private final StaffExtents extents;
    private final DecorationLayouts.Builder decorationLayouts;

    StackingLayer(StaffExtents extents, DecorationLayouts.Builder decorationLayouts) {
        this.extents = extents;
        this.decorationLayouts = decorationLayouts;
    }

    StaffExtents extents() {
        return extents;
    }

    <E extends OffsetMark & IntrinsicHeight> double stackAtAnchor(
        E element, Footprint footprint, StaffAnchor anchor) {

        return placeAtInnerEdge(element, Outline.flat(footprint), anchoredInnerEdge(footprint, anchor));
    }

    /**
     * The placement is reserved and returned, not recorded, for a caller that records it as a
     * {@link LayoutResult.DecorationLayout.Typeset}.
     */
    LayoutResult.DecorationLayout.Plain reserveAtAnchor(
        double heightSs, Footprint footprint, StaffAnchor anchor) {

        var outline = Outline.flat(footprint);
        var placed = placementAtInnerEdge(heightSs, outline, anchoredInnerEdge(footprint, anchor));
        reserve(anchor.direction(), placed, outline.profiles().outer());

        return placed;
    }

    private InnerEdge anchoredInnerEdge(Footprint footprint, StaffAnchor anchor) {
        return new InnerEdge(
            anchor.direction(), anchoredInnerEdgeYSs(footprint, anchor), anchor.marginSs());
    }

    double anchoredInnerEdgeYSs(Footprint footprint, StaffAnchor anchor) {
        var direction = anchor.direction();
        var above = direction.isUp();
        var staffPosition = anchor.staffPosition();
        var anchorSs = above ? anchorCeilingSs(staffPosition) : anchorFloorSs(staffPosition);
        var currentSs = expandedExtentYSs(direction, footprint);
        var boundSs = above ? Math.min(currentSs, anchorSs) : Math.max(currentSs, anchorSs);
        var marginSs = anchor.marginSs();

        return above ? boundSs - marginSs : boundSs + marginSs;
    }

    /**
     * Within the staff, the dot's <em>center</em>, not its edge, sits at
     * {@link StackingUtils#staccatoAnchorCeilingSs} or {@link StackingUtils#staccatoAnchorFloorSs}.
     * <p>
     * The dot reserves the outer edge of {@code outline}, its round outline, rather than the top
     * of its box. Both placement branches reserve it, and must stay in step.
     */
    <E extends OffsetMark & IntrinsicHeight> double stackStaccato(
        E element, Outline outline, AlignedSide side, int staffPosition) {

        var direction = side.direction();
        var atOrBeyondStaffEdge = direction.isUp()
            ? staffPosition <= TOP_STAFF_LINE_POSITION
            : staffPosition >= BOTTOM_STAFF_LINE_POSITION;

        if (atOrBeyondStaffEdge) {
            return placeAndReserveClamped(element, outline, side);
        }

        var centerSs = direction.isUp()
            ? staccatoAnchorCeilingSs(staffPosition)
            : staccatoAnchorFloorSs(staffPosition);

        return stackAtCenter(element, outline, side, centerSs);
    }

    /**
     * An element may have a sloped inner edge and still reserve a flat outer one — the accent
     * does — in which case nothing that later stacks outside it can nestle into its slope.
     */
    <E extends OffsetMark & IntrinsicHeight> double placeAndReserveClamped(
        E element, Outline outline, AlignedSide side) {

        var edge = new InnerEdge(
            side.direction(), clampedInnerEdgeYSs(outline, side), side.paddingSs());

        return placeAtInnerEdge(element, outline, edge);
    }

    double clampedInnerEdgeYSs(Outline outline, AlignedSide side) {
        var direction = side.direction();
        var above = direction.isUp();
        var support = extents.clearance(direction, outline.footprint().xSs(),
            outline.profiles().inner(), side.supportPadding());
        // The staff clamp pads to the staff line's ink edge, not its centerline — padding is
        // ink-to-ink (see STAFF_TOP_INK_Y_SS).
        var staffEdgeYSs = above ? STAFF_TOP_INK_Y_SS : STAFF_BOT_INK_Y_SS;
        var staffPaddingSs = side.staffPaddingSs();

        // The element's inner edge (nearest the staff): the more-outward of the support's demand and
        // staffEdge ∓ staffPadding. Above, "more outward" is the smaller Y; below, the larger.
        if (above) {
            var staffInnerYSs = staffEdgeYSs - staffPaddingSs;
            return support.present() ? Math.min(support.ySs(), staffInnerYSs) : staffInnerYSs;
        }

        var staffInnerYSs = staffEdgeYSs + staffPaddingSs;
        return support.present() ? Math.max(support.ySs(), staffInnerYSs) : staffInnerYSs;
    }

    /**
     * The inner edge need not be the one this element would demand on its own: a caller placing
     * several elements on one shared baseline computes one Y for the group.
     */
    <E extends OffsetMark & IntrinsicHeight> double placeAtInnerEdge(
        E element, Outline outline, InnerEdge edge) {

        var placed = placementAtInnerEdge(element.intrinsicHeightSs(), outline, edge);

        return reserveAndRecord(edge.direction(), element, placed, outline.profiles().outer());
    }

    /**
     * Each region clears what is already reserved above its own footprint by at least
     * {@code marginSs}, and reserves only down to its own top, so that a later mark can nestle
     * beside a shorter region.
     *
     * @param regions the mark's regions; their X offsets are from the footprint's left edge
     * @return the placement, whose Y is the top edge of the mark and whose height is the full height
     *         of the mark
     */
    LayoutResult.DecorationLayout.Plain stackAboveWithRegions(
        MarkRegions regions, Footprint footprint, double marginSs, int staffPosition) {

        var xSs = footprint.xSs();
        var anchorSs = anchorCeilingSs(staffPosition);

        // Each region finds its own ceiling, and the mark is placed by the lowest of them, so that
        // it clears everything beneath every region: elementY + bottomY <= ceiling - margin.
        var elementYSs = regions.all().stream()
            .mapToDouble(region -> {
                var regionTopSs = expandedExtentYSs(Direction.UP, region.footprintAt(xSs));

                return Math.min(regionTopSs, anchorSs) - marginSs - region.bottomYSs();
            })
            .min()
            .orElseThrow();

        // Each region reserves only down to its own top, so a later mark can nestle closer where
        // only a shorter region stands.
        for (var region : regions.all()) {
            extents.ySet(Direction.UP, region.footprintAt(xSs), elementYSs + region.yOffsetSs());
        }

        return new LayoutResult.DecorationLayout.Plain(
            xSs, elementYSs, footprint.widthSs(), regions.heightSs(), marginSs);
    }

    private static LayoutResult.DecorationLayout.Plain placementAtInnerEdge(
        double heightSs, Outline outline, InnerEdge edge) {

        var elementTopYSs = edge.direction().isUp() ? edge.ySs() - heightSs : edge.ySs();
        var footprint = outline.footprint();

        return new LayoutResult.DecorationLayout.Plain(
            footprint.xSs(), elementTopYSs, footprint.widthSs(), heightSs, edge.marginSs());
    }

    /**
     * @param side its staff-padding is unused
     */
    private <E extends OffsetMark & IntrinsicHeight> double stackAtCenter(
        E element, Outline outline, AlignedSide side, double centerSs) {

        var direction = side.direction();
        var above = direction.isUp();
        var heightSs = element.intrinsicHeightSs();
        var footprint = outline.footprint();
        var marginSs = side.paddingSs();

        // The dot's supports, read the way LilyPond reads them: the horizon padding dilates each
        // *reservation*, never the dot's own footprint (skyline.cc internal_distance pads `dim`).
        // Against a flat support the two are identical; against the tie arc's chords — the only
        // sloped thing that can lie beneath the innermost script — a widened query would instead read
        // the chord's interior up to the horizon padding beyond the dot, where a dilated support
        // holds the chord's endpoint height flat.
        var support = extents.clearance(
            direction, footprint.xSs(), outline.profiles().inner(), side.supportPadding());

        // The dot's edge nearest the staff: its bottom above the staff, its top below. It starts at
        // the ideal, uncollided note-relative position and is pushed outward by whatever lies under
        // it. Absence of support is a distinct case, not a reservation at the middle staff line.
        double innerEdgeYSs;
        double centerYSs;

        if (above) {
            innerEdgeYSs = centerSs + heightSs / 2.0;

            if (support.present()) {
                innerEdgeYSs = Math.min(innerEdgeYSs, support.ySs());
            }

            centerYSs = innerEdgeYSs - heightSs / 2.0;
        } else {
            innerEdgeYSs = centerSs - heightSs / 2.0;

            if (support.present()) {
                innerEdgeYSs = Math.max(innerEdgeYSs, support.ySs());
            }

            centerYSs = innerEdgeYSs + heightSs / 2.0;
        }

        // LilyPond quantize-position: snap the dot center outward to the next off-line space. The
        // uncollided anchor already sits in a space, so this only moves a dot that a tie (or other
        // support) has pushed off its anchor, keeping it off the staff line it would otherwise
        // land on.
        centerYSs = quantizeStaccatoCenterSs(centerYSs, direction);

        var placed = new LayoutResult.DecorationLayout.Plain(
            footprint.xSs(), centerYSs - heightSs / 2.0, footprint.widthSs(), heightSs, marginSs);

        return reserveAndRecord(direction, element, placed, outline.profiles().outer());
    }

    private double reserveAndRecord(
        Direction direction,
        OffsetMark element,
        LayoutResult.DecorationLayout.Plain placed,
        StaffExtents.Profile reserveProfile) {

        decorationLayouts.putPlain(element, placed);

        return reserve(direction, placed, reserveProfile);
    }

    private double reserve(
        Direction direction,
        LayoutResult.DecorationLayout.Plain placed,
        StaffExtents.Profile reserveProfile) {

        var reserveEdgeYSs = direction.isUp() ? placed.ySs() : placed.ySs() + placed.heightSs();
        extents.ySetProfile(direction, placed.xSs(), reserveProfile, reserveEdgeYSs);

        return reserveEdgeYSs;
    }

    /**
     * <strong>Structural and system elements only.</strong> Every note-attached element resolves its
     * supports through {@link StaffExtents#clearance} instead. This widens the <em>query</em>;
     * {@code clearance} dilates each <em>reservation</em>, as LilyPond does. The two diverge only
     * against a sloped reservation. Prefer {@code clearance} for anything new.
     */
    private double expandedExtentYSs(Direction direction, Footprint footprint) {
        return extents.yGet(direction, footprint.expandedBy(STRUCTURAL_HORIZONTAL_MARGIN_SS));
    }

    /**
     * LilyPond {@code quantize-position} for a staccato dot center: within
     * {@link StackingUtils#STACCATO_QUANTIZE_ZONE_SS} it snaps outward to a space, so a dot a tie
     * has pushed off its anchor never rests on a staff line. Beyond the zone the dot keeps its raw
     * padded position.
     */
    private static double quantizeStaccatoCenterSs(double centerYSs, Direction direction) {
        if (Math.abs(centerYSs) > STACCATO_QUANTIZE_ZONE_SS) {
            return centerYSs;
        }

        var above = direction.isUp();
        var position = centerYSs / Staff.HALF_SPACE_SS;
        var rounded = above ? Math.floor(position) : Math.ceil(position);

        // An even staff position is a staff line; push one more half-space outward to the space.
        if (((int) rounded) % 2 == 0) {
            rounded += above ? -1 : 1;
        }

        return rounded * Staff.HALF_SPACE_SS;
    }
}
