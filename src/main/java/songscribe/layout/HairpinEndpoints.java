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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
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
     * <b>Notes moved by hand.</b> When the notator's nudges make a wedge shorter, its right tip
     * moves right until the wedge has {@link HairpinMetrics#MINIMUM_LENGTH_SS}, or the length that
     * spacing gave it when that is less. It can then pass the end note and cross a hairpin that
     * starts there. A wedge that spacing itself left short stays short. A right tip that a text
     * dynamic placed does not move for this, because it would go back under the glyph that it
     * clears.
     * <p>
     * <b>Zero width.</b> A right tip left of the left tip moves onto it.
     *
     * @param lineColumns the columns of the line that has {@code hairpin} as a span
     * @return the extent of the wedge, from its left (anchor-side) tip to its right (end-side) tip
     * @invariant the footprint's width is not negative
     */
    public static Footprint footprint(Hairpin hairpin, LineColumns lineColumns) {
        var columns = lineColumns.columns();
        var wedge = new Wedge(hairpin, lineColumns.line(), columns, hairpin.range());
        var leftTip = wedge.tip(SpanEnd.LEFT);
        var rightTip = wedge.tip(SpanEnd.RIGHT);
        var leftColumn = columns.get(leftTip.columnIndex());
        var rightColumn = columns.get(rightTip.columnIndex());

        var leftXSs = leftColumn.getXSs() + leftTip.offsetSs();
        var rightXSs = rightColumn.getXSs() + rightTip.offsetSs();

        // LilyPond's Hairpin::print collapses a wedge that is too short to nothing. The least length
        // keeps a wedge visible between notes that were moved together by hand.
        var leastLengthSs = switch (rightTip.placedBy()) {
            case DYNAMIC -> 0.0;
            case NOTE -> {
                var spacedLengthSs = rightColumn.getSpacedXSs() + rightTip.offsetSs()
                    - (leftColumn.getSpacedXSs() + leftTip.offsetSs());

                yield Math.clamp(spacedLengthSs, 0.0, HairpinMetrics.MINIMUM_LENGTH_SS);
            }
        };

        return Footprint.spanning(leftXSs, Math.max(rightXSs, leftXSs + leastLengthSs));
    }

    /**
     * The room that the wedge of one hairpin needs between two columns.
     *
     * @param leftColumnIndex  the column that the left tip is measured from; it can stand before the
     *                         hairpin
     * @param rightColumnIndex the column that the right tip is measured from; it can stand after the
     *                         hairpin
     * @param distanceSs       the least distance between the origins of the two columns at which the
     *                         wedge has {@link HairpinMetrics#MINIMUM_LENGTH_SS}
     */
    record RequiredRoom(int leftColumnIndex, int rightColumnIndex, double distanceSs) {}

    /**
     * @param line    the line that has {@code hairpin} as a span
     * @param columns the columns to be spaced, which can be those of {@code line} as an edit will
     *                leave it: a text dynamic just outside the hairpin is looked for here
     * @return {@code null} when {@code columns} lacks the first or the last element of the hairpin
     */
    static @Nullable RequiredRoom requiredRoom(Hairpin hairpin, Line line, List<ElementColumn> columns) {
        var anchorIndex = indexOfElement(columns, hairpin.getAnchorElement());
        var endIndex = indexOfElement(columns, hairpin.getEndElement());

        if (anchorIndex < 0 || endIndex < 0) {
            return null;
        }

        var wedge = new Wedge(hairpin, line, columns, new ElementRange(anchorIndex, endIndex));
        var leftTip = wedge.tip(SpanEnd.LEFT);
        var rightTip = wedge.tip(SpanEnd.RIGHT);

        return new RequiredRoom(
            leftTip.columnIndex(),
            rightTip.columnIndex(),
            HairpinMetrics.MINIMUM_LENGTH_SS + leftTip.offsetSs() - rightTip.offsetSs());
    }

    private static int indexOfElement(List<ElementColumn> columns, StaffElement element) {
        for (var i = 0; i < columns.size(); i++) {
            if (element.equals(columns.get(i).getElement())) {
                return i;
            }
        }

        return -1;
    }

    /** What a tip is placed against. */
    private enum Placer {
        DYNAMIC,
        NOTE
    }

    /**
     * One tip of the wedge, as an offset, so that it can be read before the columns have positions.
     *
     * @param columnIndex the column that the tip is measured from
     * @param offsetSs    from the origin of that column
     */
    private record Tip(int columnIndex, double offsetSs, Placer placedBy) {}

    /**
     * @param columnRange where the hairpin stands in {@code columns}, which is not its range on
     *                    {@code line} when the columns are those of an edit
     */
    private record Wedge(Hairpin hairpin, Line line, List<ElementColumn> columns, ElementRange columnRange) {

        Tip tip(SpanEnd end) {
            var boundIndex = switch (end) {
                case LEFT -> columnRange.begin();
                case RIGHT -> columnRange.end();
            };
            var boundElement = columns.get(boundIndex).getElement();

            // Own bound first: in <f> both this and the back-to-back rule apply, and LilyPond's
            // Hairpin::print tests the bound for Text_interface before it scans adjacent-spanners, so
            // the wedge clears the glyph rather than stopping at the notehead center. Do not reorder.
            var ownDynamic = DynamicGeometry.on(boundElement);

            if (ownDynamic != null) {
                return new Tip(boundIndex, dynamicTipOffsetSs(ownDynamic, end), Placer.DYNAMIC);
            }

            var range = hairpin.range();
            var meetsHere = switch (end) {
                case LEFT -> Span.endingAt(range.begin());
                case RIGHT -> Span.anchoredAt(range.end());
            };

            if (line.spanRegistry().hasSpan(Hairpin.class, meetsHere)) {
                // The back-to-back case of Hairpin::print: x_points[d] = e.center() - d * padding / 3,
                // with d == LEFT == -1.
                return new Tip(
                    boundIndex,
                    NoteGeometry.getNoteheadCenterXSs(boundElement)
                        + end.inwardSign() * HairpinMetrics.BACK_TO_BACK_PADDING_SS,
                    Placer.NOTE);
            }

            var outsideIndex = switch (end) {
                case LEFT -> boundIndex - 1;
                case RIGHT -> boundIndex + 1;
            };
            var outsideDynamic = outsideIndex >= 0 && outsideIndex < columns.size()
                ? DynamicGeometry.on(columns.get(outsideIndex).getElement())
                : null;

            if (outsideDynamic != null) {
                return new Tip(outsideIndex, dynamicTipOffsetSs(outsideDynamic, end), Placer.DYNAMIC);
            }

            return new Tip(boundIndex, bareTipOffsetSs(boundElement, end), Placer.NOTE);
        }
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
