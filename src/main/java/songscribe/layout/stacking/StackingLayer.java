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
import songscribe.layout.CollisionRegion;
import songscribe.layout.DecorationContent;
import songscribe.layout.DecorationLayout;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.Footprint;
import songscribe.layout.MarkRegions;
import songscribe.layout.StaffExtents;
import songscribe.layout.SupportPadding;
import songscribe.layout.VerticalBand;

/**
 * One {@link StaffExtents} layer, the key signs that every placement clears beside it, and the
 * decoration table its placements are recorded into, with the collision-aware placement methods. A
 * method named {@code stack…} reserves its footprint in
 * {@link #extents()} and records its {@link DecorationLayout.Plain}; a method named
 * {@code reserve…} reserves it and returns where it lies, for the caller to record.
 * <p>
 * Reserve-edge convention, shared by every placing method: the reservation is written at the
 * element's outer edge (its top above the staff, its bottom below), so a neighboring tier adds its
 * own margin.
 */
final class StackingLayer {

    // Horizontal collision margin for structural/system elements (collapses between adjacent elements)
    static final double STRUCTURAL_HORIZONTAL_MARGIN_SS = 0.75; // 6px

    private final StaffExtents extents;
    private final KeySignExtents keySignExtents;
    private final DecorationLayouts.Builder decorationLayouts;

    StackingLayer(
        StaffExtents extents, KeySignExtents keySignExtents, DecorationLayouts.Builder decorationLayouts) {

        this.extents = extents;
        this.keySignExtents = keySignExtents;
        this.decorationLayouts = decorationLayouts;
    }

    /**
     * Only to reserve in. A query on these extents misses the key signs, so ask this layer for the
     * place of a mark.
     */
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
        var boundSs = expandedExtentYSs(direction, footprint, anchor.boundYSs());

        return boundSs + direction.ySign() * anchor.marginSs();
    }

    <E extends OffsetMark & IntrinsicHeight> void stackClamped(
        E element, Outline outline, AlignedSide side) {

        var edge = new InnerEdge(
            side.direction(), clampedInnerEdgeYSs(outline, side), side.paddingSs());

        stackAtInnerEdge(element, outline, edge);
    }

    double clampedInnerEdgeYSs(Outline outline, AlignedSide side) {
        return innerEdgeYSs(
            side.direction(), outline.placedInner(), side.supportPadding(), side.staffClampYSs());
    }

    double innerEdgeYSs(
        Direction direction, StaffExtents.PlacedProfile element, SupportPadding padding, double limitYSs) {

        var layerEdgeYSs = extents.innerEdgeYSs(direction, element, padding, limitYSs);

        return keySignExtents.innerEdgeYSs(direction, element, padding, layerEdgeYSs);
    }

    <E extends OffsetMark & IntrinsicHeight> void stackAtInnerEdge(
        E element, Outline outline, InnerEdge edge) {

        var direction = edge.direction();
        var heightSs = element.intrinsicHeightSs();
        var topYSs = direction.isUp() ? edge.ySs() - heightSs : edge.ySs();
        var footprint = outline.footprint();
        var placed = new DecorationLayout.Plain(
            footprint,
            new VerticalBand(topYSs, topYSs + heightSs),
            new DecorationLayout.Clearance(direction.opposite(), edge.marginSs()));
        var reserveEdgeYSs = direction.isUp() ? placed.band().topSs() : placed.band().bottomSs();

        decorationLayouts.putPlain(element, placed);
        extents.reserveProfile(direction, placed.xSs(), outline.outer(), reserveEdgeYSs);
    }

    /**
     * <strong>Structural and system elements only.</strong> This widens the <em>query</em>;
     * {@link StaffExtents#innerEdgeYSs} widens each <em>reservation</em>, as LilyPond does. The two
     * differ only against a sloped reservation. The wider look is intended: a mark placed at a
     * {@link StaffAnchor} keeps its gap from the height that a slope reaches
     * {@value #STRUCTURAL_HORIZONTAL_MARGIN_SS} staff spaces beyond the edge of the mark. Do not
     * replace this with {@code innerEdgeYSs}, which would seat the mark closer over a slope.
     */
    private double expandedExtentYSs(Direction direction, Footprint footprint, double limitYSs) {
        var expanded = footprint.expandedBy(STRUCTURAL_HORIZONTAL_MARGIN_SS);
        var layerExtentYSs = extents.outermostYSs(direction, expanded, limitYSs);

        return keySignExtents.outermostYSs(direction, expanded, layerExtentYSs);
    }
}
