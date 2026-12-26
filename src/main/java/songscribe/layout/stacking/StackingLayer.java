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
import songscribe.engraving.StaffPosition;
import songscribe.layout.CollisionRegion;
import songscribe.layout.DecorationContent;
import songscribe.layout.DecorationLayout;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.Footprint;
import songscribe.layout.MarkRegions;
import songscribe.layout.StaffExtents;
import songscribe.layout.VerticalBand;

import static songscribe.layout.stacking.StackingUtils.STACCATO_QUANTIZE_ZONE_SS;
import static songscribe.layout.stacking.StackingUtils.STAFF_BOT_INK_Y_SS;
import static songscribe.layout.stacking.StackingUtils.STAFF_TOP_INK_Y_SS;
import static songscribe.layout.stacking.StackingUtils.STRUCTURAL_HORIZONTAL_MARGIN_SS;
import static songscribe.layout.stacking.StackingUtils.anchorCeilingSs;
import static songscribe.layout.stacking.StackingUtils.anchorFloorSs;
import static songscribe.layout.stacking.StackingUtils.staccatoCenterYSs;

/**
 * One {@link StaffExtents} layer and the decoration table its placements are recorded into, with
 * the collision-aware placement methods. A method named {@code stack…} reserves its footprint in
 * {@link #extents()} and records its {@link DecorationLayout.Plain}; a method named
 * {@code reserve…} reserves it and returns where it lies, for the caller to record.
 * <p>
 * Reserve-edge convention, shared by every placing method: the reservation is written at the
 * element's outer edge (its top above the staff, its bottom below), so a neighboring tier adds its
 * own margin.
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

    /**
     * The mark clears everything already reserved on the staff side of each of its regions by at
     * least the margin of {@code anchor}, and the space beside a shorter region stays open to later
     * marks.
     *
     * @param xSs the X of the mark's left edge on the line
     * @return the Y of the top edge of the mark
     */
    double reserve(MarkRegions regions, double xSs, StaffAnchor anchor) {

        var direction = anchor.direction();
        var demandedTopsYSs = regions.all().stream()
            .mapToDouble(region -> anchoredInnerEdgeYSs(region.footprintAt(xSs), anchor)
                - edgeOffsetYSs(region, direction.opposite()));
        var topYSs = (direction.isUp() ? demandedTopsYSs.min() : demandedTopsYSs.max())
            .orElseThrow();

        for (var region : regions.all()) {
            extents.reserve(
                direction, region.footprintAt(xSs), topYSs + edgeOffsetYSs(region, direction));
        }

        return topYSs;
    }

    /**
     * @param content reserved as {@link #reserve} reserves its regions
     * @return the layout of {@code content} where it was reserved
     */
    <C extends DecorationContent> DecorationLayout.Typeset<C> reserveTypeset(
        C content, double xSs, StaffAnchor anchor) {

        return new DecorationLayout.Typeset<>(xSs, reserve(content.regions(), xSs, anchor), content);
    }

    /** @return the offset, from the top edge of the mark, of the edge that faces {@code facing} */
    private static double edgeOffsetYSs(CollisionRegion region, Direction facing) {
        return facing.isUp() ? region.yOffsetSs() : region.bottomYSs();
    }

    InnerEdge anchoredInnerEdge(Footprint footprint, StaffAnchor anchor) {
        return new InnerEdge(
            anchor.direction(), anchoredInnerEdgeYSs(footprint, anchor), anchor.marginSs());
    }

    private double anchoredInnerEdgeYSs(Footprint footprint, StaffAnchor anchor) {
        var direction = anchor.direction();
        var staffPosition = anchor.staffPosition();
        var anchorSs = direction.isUp()
            ? anchorCeilingSs(staffPosition)
            : anchorFloorSs(staffPosition);
        var boundSs = expandedExtentYSs(direction, footprint, anchorSs);

        return boundSs + direction.ySign() * anchor.marginSs();
    }

    /**
     * Inside the staff the dot is placed by its center, and the room it reserves is its round
     * outline, not its box.
     */
    <E extends OffsetMark & IntrinsicHeight> void stackStaccato(
        E element, Outline outline, AlignedSide side, StaffPosition staffPosition) {

        var direction = side.direction();
        var atOrBeyondStaffEdge = direction.isUp()
            ? staffPosition.isAtOrAboveTopStaffLine()
            : staffPosition.isAtOrBelowBottomStaffLine();

        // Both branches must reserve the same outline, or an accent stands at a different distance
        // from the dot of a note inside the staff than from that of a note at its edge.
        if (atOrBeyondStaffEdge) {
            stackClamped(element, outline, side);
        }
        else {
            stackAtCenter(element, outline, side, staccatoCenterYSs(staffPosition, direction));
        }
    }

    <E extends OffsetMark & IntrinsicHeight> void stackClamped(
        E element, Outline outline, AlignedSide side) {

        var edge = new InnerEdge(
            side.direction(), clampedInnerEdgeYSs(outline, side), side.paddingSs());

        stackAtInnerEdge(element, outline, edge);
    }

    double clampedInnerEdgeYSs(Outline outline, AlignedSide side) {
        var direction = side.direction();
        // The staff clamp pads to the staff line's ink edge, not its centerline — padding is
        // ink-to-ink (see STAFF_TOP_INK_Y_SS).
        var staffEdgeYSs = direction.isUp() ? STAFF_TOP_INK_Y_SS : STAFF_BOT_INK_Y_SS;
        var staffInnerYSs = staffEdgeYSs + direction.ySign() * side.staffPaddingSs();

        return extents.innerEdgeYSs(
            direction, outline.placedInner(), side.supportPadding(), staffInnerYSs);
    }

    <E extends OffsetMark & IntrinsicHeight> void stackAtInnerEdge(
        E element, Outline outline, InnerEdge edge) {

        var direction = edge.direction();
        var heightSs = element.intrinsicHeightSs();
        var topYSs = direction.isUp() ? edge.ySs() - heightSs : edge.ySs();
        var footprint = outline.footprint();
        var placed = new DecorationLayout.Plain(
            footprint, new VerticalBand(topYSs, topYSs + heightSs), edge.marginSs());

        reserveAndRecord(direction, element, placed, outline.outer());
    }

    /**
     * @param side its staff-padding is unused
     */
    private <E extends OffsetMark & IntrinsicHeight> void stackAtCenter(
        E element, Outline outline, AlignedSide side, double centerSs) {

        var direction = side.direction();
        var heightSs = element.intrinsicHeightSs();
        var footprint = outline.footprint();
        var marginSs = side.paddingSs();
        var halfHeightOutwardSs = direction.ySign() * heightSs / 2.0;

        // The dot's edge nearest the staff: its bottom above the staff, its top below. It starts at
        // the ideal, uncollided note-relative position and is pushed outward by whatever lies under
        // it.
        //
        // The dot's supports are read the way LilyPond reads them: the horizon padding dilates each
        // *reservation*, never the dot's own footprint (skyline.cc internal_distance pads `dim`).
        // Against a flat support the two are identical; against the tie arc's chords — the only
        // sloped thing that can lie beneath the innermost script — a widened query would instead read
        // the chord's interior up to the horizon padding beyond the dot, where a dilated support
        // holds the chord's endpoint height flat.
        var innerEdgeYSs = extents.innerEdgeYSs(direction, outline.placedInner(),
            side.supportPadding(), centerSs - halfHeightOutwardSs);

        // LilyPond quantize-position: snap the dot center outward to the next off-line space. The
        // uncollided anchor already sits in a space, so this only moves a dot that a tie (or other
        // support) has pushed off its anchor, keeping it off the staff line it would otherwise
        // land on.
        var centerYSs =
            quantizeStaccatoCenterSs(innerEdgeYSs + halfHeightOutwardSs, direction);

        var topYSs = centerYSs - heightSs / 2.0;
        var placed = new DecorationLayout.Plain(
            footprint, new VerticalBand(topYSs, topYSs + heightSs), marginSs);

        reserveAndRecord(direction, element, placed, outline.outer());
    }

    private <E extends OffsetMark & IntrinsicHeight> void reserveAndRecord(
        Direction direction,
        E element,
        DecorationLayout.Plain placed,
        StaffExtents.OuterProfile reserveProfile) {

        var reserveEdgeYSs = direction.isUp() ? placed.band().topSs() : placed.band().bottomSs();

        decorationLayouts.putPlain(element, placed);
        extents.reserveProfile(direction, placed.xSs(), reserveProfile, reserveEdgeYSs);
    }

    /**
     * <strong>Structural and system elements only.</strong> This widens the <em>query</em>;
     * {@link StaffExtents#innerEdgeYSs} widens each <em>reservation</em>, as LilyPond does. The two
     * differ only against a sloped reservation. The wider look is intended: a mark placed at a
     * {@link StaffAnchor} keeps its gap from the height that a slope reaches
     * {@value StackingUtils#STRUCTURAL_HORIZONTAL_MARGIN_SS} staff spaces beyond the edge of the
     * mark. Do not replace this with {@code innerEdgeYSs}, which would seat the mark closer over a
     * slope.
     */
    private double expandedExtentYSs(Direction direction, Footprint footprint, double limitYSs) {
        return extents.outermostYSs(
            direction, footprint.expandedBy(STRUCTURAL_HORIZONTAL_MARGIN_SS), limitYSs);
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

        var position = centerYSs / Staff.HALF_SPACE_SS;
        var rounded = direction.isUp() ? Math.floor(position) : Math.ceil(position);

        // An even staff position is a staff line; push one more half-space outward to the space.
        if (((int) rounded) % 2 == 0) {
            rounded += direction.ySign();
        }

        return rounded * Staff.HALF_SPACE_SS;
    }
}
