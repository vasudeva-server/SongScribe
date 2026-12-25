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

import java.util.OptionalDouble;

import songscribe.dom.AttachmentKind;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.engraving.HairpinMetrics;

/**
 * Resolves the drawn horizontal endpoints of a {@link Hairpin}, a port of the left/right loop in
 * LilyPond's {@code Hairpin::print}. {@code Hairpin} is a DOM type and may not depend on
 * {@code songscribe.layout}, so the endpoint rules live here.
 * <p>
 * Each tip is <em>assigned</em> from the first rule that applies, never clamped back to its note
 * column, so a wedge preceded by a text dynamic legitimately starts left of its anchor column's
 * origin. The one clamp is between the two tips, stated on {@link #compute}.
 * <p>
 * LilyPond's non-musical-bound padding rule is not ported: a SongScribe bound is always a note.
 * Do not add it speculatively.
 */
public final class HairpinEndpoints {

    private HairpinEndpoints() {
    }

    /**
     * Computes the drawn endpoints of {@code hairpin}, by three rules.
     * <p>
     * <b>Tip precedence.</b> Each tip takes the first of these that applies, the right tip
     * mirroring the left:
     * <ol>
     *   <li>a text dynamic on the hairpin's own bound — its anchor for the left tip, its end for
     *       the right: the tip stops {@link HairpinMetrics#BOUND_PADDING_SS} clear of the dynamic's
     *       advance box, on the side facing the wedge;</li>
     *   <li>another hairpin meeting this one on that bound — one ending on the anchor, or one
     *       anchored on the end: the tip stops {@link HairpinMetrics#BACK_TO_BACK_PADDING_SS}
     *       from the bound's notehead center, on the wedge's side of it;</li>
     *   <li>a text dynamic on the element just outside the bound — before the anchor, or after the
     *       end: the tip stops {@link HairpinMetrics#BOUND_PADDING_SS} clear of its advance box;</li>
     *   <li>otherwise, the anchor column's origin for the left tip, and the end notehead's right
     *       edge for the right.</li>
     * </ol>
     * <p>
     * <b>Minimum length.</b> When a wedge comes out shorter than
     * {@link HairpinMetrics#MINIMUM_LENGTH_SS}, its right tip moves right until it is that long,
     * unless a dynamic placed the right tip.
     * <p>
     * <b>A dynamic-placed right tip.</b> A right tip a text dynamic placed (rule 1 or 3) is not
     * lengthened, since lengthening would drive it back under the glyph it clears. It moves only
     * when it falls left of the left tip, and then only onto it: the wedge has zero width.
     *
     * @param hairpin the hairpin to place; its own bounds are read from {@link Hairpin#range()}
     * @return from the left (anchor-side) tip to the right (end-side) tip, absolute, in staff spaces
     * @invariant the footprint's width is not negative
     */
    public static Footprint compute(Hairpin hairpin, LineColumns lineColumns) {
        var x1Ss = tip(hairpin, lineColumns, SpanEnd.LEFT).xSs();
        var rightTip = tip(hairpin, lineColumns, SpanEnd.RIGHT);
        var x2Ss = rightTip.xSs();

        if (rightTip.placedBy() == Placer.DYNAMIC) {
            // Widening moves the right tip and nothing else, so here it would drive the wedge
            // straight back under the glyph the padding just cleared. LilyPond does not widen at
            // all — it warns and collapses a negative width (hairpin.cc:292-298) — so do only that
            // much. This does move a dynamic-placed tip, but only out of a negative width.
            x2Ss = Math.max(x2Ss, x1Ss);
        } else if (x2Ss - x1Ss < HairpinMetrics.MINIMUM_LENGTH_SS) {
            // LilyPond warns "crescendo too small" and collapses to 0; extending rightward keeps
            // the wedge visible. Safe even when a dynamic placed the *left* tip: widening moves
            // the right tip away from that glyph, and a dynamic anywhere on the right would have
            // placed the right tip instead, taking the branch above. The spacing floor in
            // HorizontalSpacingCalculator.hairpinReservationFloorSs makes this rare.
            x2Ss = x1Ss + HairpinMetrics.MINIMUM_LENGTH_SS;
        }

        return Footprint.spanning(x1Ss, x2Ss);
    }

    private enum Placer {
        DYNAMIC,
        MEETING_HAIRPIN,
        COLUMN
    }

    private record Tip(double xSs, Placer placedBy) {
    }

    /**
     * @param meetsHere matches a hairpin whose opposite end is on this bound
     */
    private record Bound(int index, ElementColumn column, Span.RangePredicate meetsHere) {

        static Bound of(Hairpin hairpin, LineColumns lineColumns, SpanEnd end) {
            var range = hairpin.range();
            var spanColumns = lineColumns.spanColumns(hairpin);

            return switch (end) {
                case LEFT -> new Bound(
                    range.begin(), spanColumns.anchorColumn(), Span.endingAt(range.begin()));
                case RIGHT -> new Bound(
                    range.end(), spanColumns.endColumn(), Span.anchoredAt(range.end()));
            };
        }
    }

    /**
     * @return 1 when the wedge is to the right of {@code end}, and -1 when it is to the left
     */
    private static int intoWedge(SpanEnd end) {
        return switch (end) {
            case LEFT -> 1;
            case RIGHT -> -1;
        };
    }

    private static Tip tip(Hairpin hairpin, LineColumns lineColumns, SpanEnd end) {
        var bound = Bound.of(hairpin, lineColumns, end);
        var column = bound.column();
        var intoWedge = intoWedge(end);

        // Own bound first: in <f> both this and the back-to-back rule apply, and LilyPond checks
        // the bound's text interface (hairpin.cc:216) before the adjacent-spanners scan (:222), so
        // the wedge clears the glyph rather than stopping at the notehead center. Do not reorder.
        var ownBound = dynamicTipXSs(lineColumns, bound.index(), end);

        if (ownBound.isPresent()) {
            return new Tip(ownBound.getAsDouble(), Placer.DYNAMIC);
        }

        if (hasOtherHairpin(hairpin, lineColumns.line(), bound.meetsHere())) {
            // hairpin.cc:257 — x_points[d] = e.center() - d * padding / 3, with d == LEFT == -1.
            return new Tip(
                column.getNoteheadCenterXSs() + intoWedge * HairpinMetrics.BACK_TO_BACK_PADDING_SS,
                Placer.MEETING_HAIRPIN);
        }

        var outsideBound = dynamicTipXSs(lineColumns, bound.index() - intoWedge, end);

        if (outsideBound.isPresent()) {
            return new Tip(outsideBound.getAsDouble(), Placer.DYNAMIC);
        }

        return new Tip(column.getXSs() + bareTipOffsetSs(column.getElement(), end), Placer.COLUMN);
    }

    /**
     * Deliberately unclamped — the result may legitimately fall outside the hairpin's own columns.
     * Serves both the own-bound and adjacent-element callers; do not split it into two variants.
     * An index outside the line yields empty, so callers may pass an index one outside the bound
     * unchecked.
     */
    private static OptionalDouble dynamicTipXSs(LineColumns lineColumns, int index, SpanEnd end) {
        var line = lineColumns.line();

        if (!line.hasIndex(index)) {
            return OptionalDouble.empty();
        }

        var element = line.getElement(index);
        var dynamic = element.findAttachment(AttachmentKind.DYNAMIC);

        if (dynamic == null) {
            return OptionalDouble.empty();
        }

        return OptionalDouble.of(
            lineColumns.require(element).getXSs() + dynamicTipOffsetSs(element, dynamic, end));
    }

    /**
     * Taking only the first match is safe: each side queries the <em>opposite</em> bound.
     */
    private static boolean hasOtherHairpin(
        Hairpin hairpin, Line line, Span.RangePredicate matches) {
        var neighbor = line.spanRegistry().findFirstSpan(Hairpin.class, matches);

        return neighbor != null && neighbor != hairpin;
    }

    /**
     * The offset of a tip from the origin of its own element's column, where that element alone
     * decides the tip: beside its text dynamic, and otherwise at the element's own edge. An offset
     * and not an absolute X, so that it can be read before the columns have positions.
     *
     * @param element the element on the bound at {@code end}
     */
    static double ownTipOffsetSs(StaffElement element, SpanEnd end) {
        var dynamic = element.findAttachment(AttachmentKind.DYNAMIC);

        if (dynamic == null) {
            return bareTipOffsetSs(element, end);
        }

        return dynamicTipOffsetSs(element, dynamic, end);
    }

    private static double bareTipOffsetSs(StaffElement element, SpanEnd end) {
        return switch (end) {
            case LEFT -> 0;
            case RIGHT -> element.getGlyphWidthSs();
        };
    }

    /**
     * A hairpin pads away from the advance box, not the ink box, because that is the box LilyPond
     * measures.
     */
    private static double dynamicTipOffsetSs(
        StaffElement element, DynamicAttachment dynamic, SpanEnd end) {

        var facingEdgeOffsetSs = switch (end) {
            case LEFT -> DynamicGeometry.advanceRightOffsetSs(element, dynamic);
            case RIGHT -> DynamicGeometry.advanceLeftOffsetSs(element, dynamic);
        };

        return facingEdgeOffsetSs + intoWedge(end) * HairpinMetrics.BOUND_PADDING_SS;
    }

}
