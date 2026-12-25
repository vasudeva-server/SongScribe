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

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.IntrinsicHeight;
import songscribe.dom.NoteElement;
import songscribe.dom.OffsetMark;
import songscribe.dom.Tuplet;
import songscribe.layout.Beaming;
import songscribe.layout.Chord;
import songscribe.layout.DynamicGeometry;
import songscribe.layout.ElementColumn;
import songscribe.layout.EndingBracketGeometry;
import songscribe.layout.Footprint;
import songscribe.layout.HairpinEndpoints;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineColumns;
import songscribe.layout.StaffExtents;
import songscribe.layout.TupletGeometry;

/**
 * Stacks structural-tier decorations (tier 3): tuplets, hairpins, text dynamics,
 * and endings (volta brackets).
 */
public class StructuralStacker {

    public static final double HAIRPIN_MARGIN_SS = 1.0;
    public static final double ENDING_MARGIN_SS = 1.0;

    /**
     * How far below a dynamics group's shared reference line a text dynamic's glyph baseline sits,
     * from LilyPond's {@code DynamicText.Y-offset}.
     * <p>
     * Not to be confused with {@link NoteAttachedStacker#DYNAMIC_PADDING_SS}, which happens to
     * share this value but means something else entirely. Do not collapse the two.
     */
    public static final double DYNAMIC_TEXT_BASELINE_OFFSET_SS = 0.6;

    // A text dynamic keeps one gap from whatever lies beneath it, notehead or staff line, so its
    // staff padding is its padding. LilyPond's smaller DynamicLineSpanner staff-padding would seat
    // a dynamic over a note inside the staff closer than one over a note above it. It looks for
    // supports as far as the structural horizontal margin.
    private static final AlignedSide DYNAMIC_SIDE = new AlignedSide(Direction.UP,
        NoteAttachedStacker.DYNAMIC_PADDING_SS, NoteAttachedStacker.DYNAMIC_PADDING_SS,
        StackingUtils.STRUCTURAL_HORIZONTAL_MARGIN_SS);

    private final StackingContext context;
    private final StackingLayer structuralLayer;

    public StructuralStacker(StackingContext context, StaffExtents structuralExtents) {
        this.context = context;
        structuralLayer =
            new StackingLayer(structuralExtents, context.getBuilder().decorationLayouts());
    }

    /** Split from {@link #stackRemaining} because the outside-priority scripts stack between the two. */
    public void stackTuplets() {
        stackTuplets(context.getLineColumns(), context.getBuilder());
    }

    /** Hairpins and text dynamics are placed together, group by group, since a group shares one reference line. */
    public void stackRemaining() {
        var lineColumns = context.getLineColumns();

        // Tier 3b/3c: hairpins and text dynamics, in left-to-right group order
        for (var group : DynamicGrouper.group(lineColumns.line())) {
            stackDynamicsGroup(group, lineColumns);
        }

        // Tier 3d: Volta brackets (endings)
        stackEndings(lineColumns, context.getBuilder());
    }

    private void stackTuplets(LineColumns lineColumns, LayoutResult.Builder builder) {
        for (var tuplet : lineColumns.line().spanRegistry().findSpans(Tuplet.class)) {
            var spanColumns = lineColumns.spanColumns(tuplet);
            var anchorColumn = spanColumns.anchorColumn();
            var endColumn = spanColumns.endColumn();

            var style = TupletGeometry.Style.from(tuplet);
            var heightSs = style.heightSs();
            var marginSs = style.marginSs();
            var elementRun = Footprint.spanning(anchorColumn.getXSs(), endColumn.getXSs());
            var extent = TupletGeometry.BracketExtent.of(elementRun, spanColumns);

            var obstacles = collectNonRestSpannedColumns(tuplet, lineColumns).stream()
                .map(column -> new TupletGeometry.ColumnObstacle(
                    column, rawObstacleTopSs(column), scriptObstacles(column)))
                .toList();

            // The clearance has already folded in every spanned tip along the slope, so the box is
            // placed against that ceiling verbatim — re-combining with the flat note skyline (the
            // expanded extents query) would re-flatten an ascending bracket up to its peak,
            // defeating the slope. The box geometry is inlined: the box bottom (bracketed: the bottom
            // of the arms' ink; number-only: the number's ink bottom) sits marginSs above the tip, so the box
            // top is a further heightSs out. Either way the box top lands at
            // TupletMetrics.BRACKET_PADDING_SS plus half an ink height above the tip — the number's
            // ink top.
            var clearance = extent.clearanceChord(obstacles);
            var dySs = clearance.yEndSs() - clearance.yStartSs();
            var finalLeftYSs = clearance.yStartSs() - marginSs - heightSs;

            // Reserve the bracket's true sloped outer edge so later structural elements and line
            // sizing see the tilted silhouette rather than a flat approximation of it.
            structuralLayer.extents().ySetSloped(Direction.UP, new Chord(
                clearance.xStartSs(), clearance.xEndSs(), finalLeftYSs, finalLeftYSs + dySs));

            var run = extent.run();
            builder.decorationLayouts().putTuplet(tuplet,
                new LayoutResult.DecorationLayout.Sloped(
                    run.xSs(), finalLeftYSs, dySs, run.widthSs(), heightSs, marginSs));
        }
    }

    /** A beamed up-stem's natural stem tip sits below the beam; the beam's outer edge is the real ceiling. */
    double rawObstacleTopSs(ElementColumn column) {
        var element = column.getElement();
        var naturalTopYSs = column.absoluteBand().topSs();

        if (column.beaming() == Beaming.BEAMED
            && element instanceof NoteElement note
            && note.isStemUp()) {
            return context.getBuilder().requireStemLayout(note).topYSs();
        }

        return naturalTopYSs;
    }

    /** Only staccato and accent count; the outer scripts (trill, fermata) float outside the bracket. */
    private List<TupletGeometry.ScriptObstacle> scriptObstacles(ElementColumn column) {
        var obstacles = new ArrayList<TupletGeometry.ScriptObstacle>();

        if (!(column.getElement() instanceof NoteElement note)) {
            return obstacles;
        }

        var builder = context.getBuilder();

        for (var type : List.of(ArticulationType.STACCATO, ArticulationType.ACCENT)) {
            var articulation = note.findArticulation(type);

            if (articulation == null) {
                continue;
            }

            var layout = builder.decorationLayouts().requireDecorationLayout(articulation);

            obstacles.add(
                new TupletGeometry.ScriptObstacle(layout.ySs(), layout.xSs() + layout.widthSs() / 2.0));
        }

        return obstacles;
    }

    /** Leading, trailing, and interior rests are all excluded. */
    static List<ElementColumn> collectNonRestSpannedColumns(Tuplet tuplet, LineColumns lineColumns) {
        var line = lineColumns.line();
        var columns = new ArrayList<ElementColumn>();
        var range = tuplet.range();

        for (var i = range.begin(); i <= range.end(); i++) {
            var column = lineColumns.require(line.getElement(i));

            if (column.isRest()) {
                continue;
            }

            columns.add(column);
        }

        return columns;
    }

    /**
     * No member may reserve its space before the demand of every member is measured: a member that
     * did would push its neighbors off the shared line.
     */
    private void stackDynamicsGroup(DynamicGrouper.Group group, LineColumns lineColumns) {
        var members = group.members();

        var placements = new ArrayList<DynamicPlacement<?>>(members.size());
        var groupReferenceYSs = Double.POSITIVE_INFINITY;

        for (var member : members) {
            var placement = resolvePlacement(member, lineColumns);
            placements.add(placement);
            // All dynamics sit above the staff, so the most outward demand is the smallest Y.
            groupReferenceYSs = Math.min(groupReferenceYSs, placement.demandedReferenceYSs());
        }

        for (var placement : placements) {
            structuralLayer.placeAtInnerEdge(placement.element(),
                Outline.flat(placement.footprint()), placement.innerEdgeFor(groupReferenceYSs));
        }
    }

    /** Reserves nothing. */
    private DynamicPlacement<?> resolvePlacement(DynamicGrouper.Member member, LineColumns lineColumns) {
        return switch (member) {
            case DynamicGrouper.Member.OfHairpin hairpinMember ->
                resolveHairpinPlacement(hairpinMember.hairpin(), lineColumns);
            case DynamicGrouper.Member.OfDynamic dynamicMember ->
                resolveDynamicPlacement(dynamicMember.geometry(), lineColumns);
        };
    }

    private DynamicPlacement<Hairpin> resolveHairpinPlacement(Hairpin hairpin, LineColumns lineColumns) {
        var footprint = HairpinEndpoints.footprint(hairpin, lineColumns);
        var anchor = hairpinAnchor(hairpin);
        var aloneEdge = new InnerEdge(anchor.direction(),
            structuralLayer.anchoredInnerEdgeYSs(footprint, anchor), HAIRPIN_MARGIN_SS);

        return new DynamicPlacement<>(
            hairpin, footprint, aloneEdge, hairpin.intrinsicHeightSs() / 2);
    }

    private static StaffAnchor hairpinAnchor(Hairpin hairpin) {
        var staffPosition = hairpin.getAnchorElement().seatSp().value();

        return new StaffAnchor(Direction.UP, staffPosition, HAIRPIN_MARGIN_SS);
    }

    private DynamicPlacement<DynamicAttachment> resolveDynamicPlacement(
        DynamicGeometry geometry, LineColumns lineColumns) {

        var footprint = geometry.footprint(lineColumns);

        // Dynamics share a baseline instead of centering on the group's line, the only alignment
        // that reads level across p, f and mf. The ink's bottom is positive because a descender
        // drops below the baseline.
        var innerEdgeOffsetSs = DYNAMIC_TEXT_BASELINE_OFFSET_SS + geometry.inkSs().bottomSs();
        var aloneEdge = new InnerEdge(DYNAMIC_SIDE.direction(),
            structuralLayer.clampedInnerEdgeYSs(Outline.flat(footprint), DYNAMIC_SIDE),
            DYNAMIC_SIDE.paddingSs());

        return new DynamicPlacement<>(geometry.dynamic(), footprint, aloneEdge, innerEdgeOffsetSs);
    }

    /**
     * The demand of one member of a dynamics group, before the shared line is known.
     *
     * @param aloneEdge         the inner edge the member would have if it were alone
     * @param innerEdgeOffsetSs how far the member's inner edge sits below the group's reference line
     */
    private record DynamicPlacement<E extends OffsetMark & IntrinsicHeight>(
        E element,
        Footprint footprint,
        InnerEdge aloneEdge,
        double innerEdgeOffsetSs) {

        double demandedReferenceYSs() {
            return aloneEdge.ySs() - innerEdgeOffsetSs;
        }

        InnerEdge innerEdgeFor(double groupReferenceYSs) {
            return new InnerEdge(aloneEdge.direction(),
                groupReferenceYSs + innerEdgeOffsetSs, aloneEdge.marginSs());
        }
    }

    private void stackEndings(LineColumns lineColumns, LayoutResult.Builder builder) {
        var line = lineColumns.line();

        for (var ending : line.spanRegistry().findSpans(Ending.class)) {
            var brackets = EndingBracketGeometry.computeBracketRanges(
                ending,
                line,
                element -> lineColumns.require(element));

            var regions = brackets.collisionRegions();
            var staffPosition = ending.getAnchorElement().seatSp().value();

            var placed = structuralLayer.reserveAbove(
                regions, brackets.inkFootprint().xSs(), staffPosition, ENDING_MARGIN_SS);

            builder.decorationLayouts().putEnding(
                ending, LayoutResult.DecorationLayout.Volta.of(placed, brackets));
        }
    }

}
