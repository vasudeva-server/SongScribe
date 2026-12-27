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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.Line;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * What a rubber-band drag on one line may select, and how far across the staff it may reach.
 * Both answers come from here so a painted band never lies over notation that refuses to
 * highlight; neither limit nor membership is derived anywhere else.
 * <p>
 * The band is the interval between the press point and the pointer, and neither end is widened
 * to the notation under it, so the band's edge tracks the pointer even inside a column.
 * <p>
 * The song's auto-maintained terminal is never swept.
 * <p>
 * An instance is a snapshot of one layout. Build a new one per drag event, since a line's content
 * can change under a live gesture.
 * <p>
 * The left limit never exceeds the right limit.
 */
public final class SweepRange {

    /**
     * Document pixels rather than view pixels, so the reachable range is the same music at every
     * zoom.
     */
    private static final DocPx HEADER_GAP = new DocPx(1.0);

    private final List<ElementColumn> columns;
    private final double leftLimitSs;
    private final double rightLimitSs;

    private SweepRange(List<ElementColumn> columns, double leftLimitSs, double rightLimitSs) {
        this.columns = columns;
        this.leftLimitSs = leftLimitSs;
        this.rightLimitSs = rightLimitSs;
    }

    /**
     * @param layoutResult of a line that holds the elements that the result lays out
     * @return {@code null} when the line holds nothing a drag could select (empty, or only the
     *         terminal)
     */
    public static @Nullable SweepRange from(LayoutResult layoutResult) {
        var line = layoutResult.lineColumns().line();
        var sweepableCount = line.effectiveElementCount();

        if (sweepableCount == 0) {
            return null;
        }

        var columns = new ArrayList<ElementColumn>(sweepableCount);

        for (var elementIndex = 0; elementIndex < sweepableCount; elementIndex++) {
            columns.add(layoutResult.requireElementColumn(line.getElement(elementIndex)));
        }

        var rightLimitSs = rightLimitSs(line, layoutResult, sweepableCount);
        var leftLimitSs = layoutResult.staffHeader().rightEdgeXSs() + DocumentScale.toSs(HEADER_GAP).value();

        return new SweepRange(columns, leftLimitSs, rightLimitSs);
    }

    /**
     * The band between two mouse positions, in either order. A drag reaches from just right of the
     * staff header to the end of the staff, or to the song's terminal on the line that holds it: the
     * limits are the <i>staff</i> rather than the music on it.
     *
     * @invariant neither end of the band is past a limit; an end that would be is brought to the limit
     * @invariant an end inside the limits is where the mouse position is, also inside an element
     */
    public Band band(double anchorSs, double leadSs) {
        var anchorLimitedSs = clamp(anchorSs);
        var leadLimitedSs = clamp(leadSs);

        return new Band(
            Math.min(anchorLimitedSs, leadLimitedSs), Math.max(anchorLimitedSs, leadLimitedSs));
    }

    private double clamp(double xSs) {
        return Math.clamp(xSs, leftLimitSs, rightLimitSs);
    }

    private static double rightLimitSs(Line line, LayoutResult layoutResult, int sweepableCount) {
        if (sweepableCount == line.elementCount()) {
            return line.getSong().getLineWidthSs().value();
        }

        return layoutResult.requireElementColumn(line.getElement(sweepableCount)).getLeftEdgeXSs();
    }

    /** One band of a drag. It has no vertical extent of its own; it always spans the staff. */
    public final class Band {

        private final double leftSs;
        private final double rightSs;

        private Band(double leftSs, double rightSs) {
            this.leftSs = leftSs;
            this.rightSs = rightSs;
        }

        public Ss leftSs() {
            return new Ss(leftSs);
        }

        public Ss rightSs() {
            return new Ss(rightSs);
        }

        /**
         * A column is touched the moment the band reaches its ink, which includes a leading
         * accidental and trailing augmentation dots. Vertical position is not consulted.
         *
         * @return {@code null} when the band touches no column
         */
        public @Nullable ElementRange overlapping() {
            @Nullable Integer begin = null;
            @Nullable Integer end = null;

            for (var elementIndex = 0; elementIndex < columns.size(); elementIndex++) {
                var column = columns.get(elementIndex);

                if (column.getLeftEdgeXSs() <= rightSs && column.getRightEdgeXSs() >= leftSs) {
                    if (begin == null) {
                        begin = elementIndex;
                    }

                    end = elementIndex;
                }
            }

            return begin == null || end == null ? null : new ElementRange(begin, end);
        }
    }
}
