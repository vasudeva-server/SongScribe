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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.engraving.HairpinMetrics;

/**
 * Where the two tips of a {@link Hairpin}'s wedge fall horizontally, by the rules of LilyPond's
 * {@code Hairpin::print}.
 */
public final class HairpinEndpoints {

    private HairpinEndpoints() {
    }

    /**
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
     * No tip is held within the hairpin's own columns: a tip beside a text dynamic before the
     * anchor lies left of the anchor column.
     * <p>
     * <b>Minimum length.</b> When a wedge comes out shorter than
     * {@link HairpinMetrics#MINIMUM_LENGTH_SS}, its right tip moves right until it is that long,
     * unless a dynamic placed the right tip.
     * <p>
     * <b>A dynamic-placed right tip.</b> A right tip a text dynamic placed (rule 1 or 3) is not
     * lengthened, since lengthening would drive it back under the glyph it clears. It moves only
     * when it falls left of the left tip, and then only onto it: the wedge has zero width.
     *
     * @param lineColumns the columns of the line that has {@code hairpin} as a span
     * @return the extent of the wedge, from its left (anchor-side) tip to its right (end-side) tip
     * @invariant the footprint's width is not negative
     */
    public static Footprint compute(Hairpin hairpin, LineColumns lineColumns) {
        var x1Ss = tip(hairpin, lineColumns, SpanEnd.LEFT).xSs();
        var rightTip = tip(hairpin, lineColumns, SpanEnd.RIGHT);
        var x2Ss = rightTip.xSs();

        if (rightTip.placedBy() == Placer.DYNAMIC) {
            // LilyPond does not widen at all: it warns and collapses a negative width
            // (hairpin.cc:292-298).
            x2Ss = Math.max(x2Ss, x1Ss);
        } else if (x2Ss - x1Ss < HairpinMetrics.MINIMUM_LENGTH_SS) {
            // LilyPond warns "crescendo too small" and collapses to 0; extending rightward keeps
            // the wedge visible. Safe even when a dynamic placed the *left* tip: widening moves
            // the right tip away from that glyph, and a dynamic anywhere on the right would have
            // placed the right tip instead, taking the branch above.
            x2Ss = x1Ss + HairpinMetrics.MINIMUM_LENGTH_SS;
        }

        return Footprint.spanning(x1Ss, x2Ss);
    }

    /** What a tip is placed against. */
    private enum Placer {
        DYNAMIC,
        NOTE
    }

    /** One tip of the wedge. */
    private record Tip(double xSs, Placer placedBy) {
    }

    /**
     * The end of the hairpin that a tip is placed on, with what around it can move the tip.
     *
     * @param outsideDynamic the dynamic on the element just outside the bound; null when the line
     *                       has no such element, or that element has no dynamic
     * @param meetsHere      matches a hairpin whose opposite end is on this bound
     */
    private record Bound(
        ElementColumn column,
        @Nullable DynamicGeometry outsideDynamic,
        Span.RangePredicate meetsHere
    ) {

        static Bound of(Hairpin hairpin, LineColumns lineColumns, SpanEnd end) {
            var range = hairpin.range();
            var spanColumns = lineColumns.spanColumns(hairpin);
            var line = lineColumns.line();

            return switch (end) {
                case LEFT -> new Bound(
                    spanColumns.anchorColumn(),
                    dynamicAt(line, range.begin() - 1),
                    Span.endingAt(range.begin()));
                case RIGHT -> new Bound(
                    spanColumns.endColumn(),
                    dynamicAt(line, range.end() + 1),
                    Span.anchoredAt(range.end()));
            };
        }

        private static @Nullable DynamicGeometry dynamicAt(Line line, int index) {
            return line.hasIndex(index) ? DynamicGeometry.on(line.getElement(index)) : null;
        }
    }

    private static Tip tip(Hairpin hairpin, LineColumns lineColumns, SpanEnd end) {
        var bound = Bound.of(hairpin, lineColumns, end);
        var column = bound.column();
        var element = column.getElement();

        // Own bound first: in <f> both this and the back-to-back rule apply, and LilyPond checks
        // the bound's text interface (hairpin.cc:216) before the adjacent-spanners scan (:222), so
        // the wedge clears the glyph rather than stopping at the notehead center. Do not reorder.
        var ownDynamic = DynamicGeometry.on(element);

        if (ownDynamic != null) {
            return new Tip(dynamicTipXSs(lineColumns, ownDynamic, end), Placer.DYNAMIC);
        }

        if (lineColumns.line().spanRegistry().hasSpan(Hairpin.class, bound.meetsHere())) {
            // hairpin.cc:257 — x_points[d] = e.center() - d * padding / 3, with d == LEFT == -1.
            return new Tip(
                column.getNoteheadCenterXSs()
                    + end.inwardSign() * HairpinMetrics.BACK_TO_BACK_PADDING_SS,
                Placer.NOTE);
        }

        var outsideDynamic = bound.outsideDynamic();

        if (outsideDynamic != null) {
            return new Tip(dynamicTipXSs(lineColumns, outsideDynamic, end), Placer.DYNAMIC);
        }

        return new Tip(column.getXSs() + bareTipOffsetSs(element, end), Placer.NOTE);
    }

    private static double dynamicTipXSs(LineColumns lineColumns, DynamicGeometry dynamic, SpanEnd end) {
        return lineColumns.require(dynamic.element()).getXSs() + dynamicTipOffsetSs(dynamic, end);
    }

    /**
     * This is an offset and not an X on the line, so that it can be read before the columns have
     * positions.
     *
     * @param element the element on the hairpin's bound at {@code end}
     * @return the offset, from the origin of the column of {@code element}, of the tip that this
     *     element alone decides: by rule 1 of {@link #compute} when it has a text dynamic, and by
     *     rule 4 otherwise
     */
    static double ownTipOffsetSs(StaffElement element, SpanEnd end) {
        var dynamic = DynamicGeometry.on(element);

        if (dynamic == null) {
            return bareTipOffsetSs(element, end);
        }

        return dynamicTipOffsetSs(dynamic, end);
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
    private static double dynamicTipOffsetSs(DynamicGeometry dynamic, SpanEnd end) {
        var facingEdgeOffsetSs = switch (end) {
            case LEFT -> dynamic.advanceRightOffsetSs();
            case RIGHT -> dynamic.advanceLeftOffsetSs();
        };

        return facingEdgeOffsetSs + end.inwardSign() * HairpinMetrics.BOUND_PADDING_SS;
    }

}
