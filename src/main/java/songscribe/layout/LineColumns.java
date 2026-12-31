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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.DoubleStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;

/**
 * The columns of one line's layout, in line order and by the element each column lays out.
 *
 * <p>There is one column for every element of the line as it was laid out, so a lookup of such an
 * element uses {@link #require}: a missing column there is a defect in the layout, not a state of
 * the song. {@link #find} is for a caller that can ask about an element the line does not hold.
 *
 * <p>The line can be edited after it was laid out, so an index into {@link #line()} matches the
 * columns only while the line is as it was laid out.
 */
public final class LineColumns {

    private final Line line;
    private final List<ElementColumn> columns;
    private final Map<StaffElement, ElementColumn> columnsByElement;

    private LineColumns(
        Line line, List<ElementColumn> columns, Map<StaffElement, ElementColumn> columnsByElement) {
        this.line = line;
        this.columns = columns;
        this.columnsByElement = columnsByElement;
    }

    static LineColumns of(Line line, ElementColumnBuilder builder) {
        var elementCount = line.elementCount();
        var columns = new ArrayList<ElementColumn>(elementCount);

        for (var i = 0; i < elementCount; i++) {
            columns.add(builder.columnAt(line, i));
        }

        return holding(line, columns);
    }

    /** @param columns column {@code i} lays out element {@code i} of {@code line} */
    private static LineColumns holding(Line line, List<ElementColumn> columns) {
        var byElement = new HashMap<StaffElement, ElementColumn>(columns.size() * 2);

        for (var column : columns) {
            byElement.put(column.getElement(), column);
        }

        return new LineColumns(line, List.copyOf(columns), Map.copyOf(byElement));
    }

    /** @return new columns of the same line; these keep their place */
    LineColumns displacedBy(ColumnDisplacement displacement) {
        var displaced = new ArrayList<ElementColumn>(columns.size());

        for (var i = 0; i < columns.size(); i++) {
            displaced.add(columns.get(i).displacedBy(displacement.shiftSsAt(i)));
        }

        return holding(line, displaced);
    }

    public Line line() {
        return line;
    }

    /**
     * @param element an element of the line these columns lay out
     */
    public ElementColumn require(StaffElement element) {
        var column = columnsByElement.get(element);

        if (column == null) {
            throw new IllegalStateException("no column for " + element + " in the line being laid out");
        }

        return column;
    }

    /**
     * @return {@code null} when no column lays out {@code element}, as for an element of another
     *     line or one not yet inserted
     */
    public @Nullable ElementColumn find(StaffElement element) {
        return columnsByElement.get(element);
    }

    /**
     * @param note      an element of the line these columns lay out, that satisfies
     *                  {@link songscribe.dom.ElementType#isNoteWithStem()}
     * @param direction the direction the stem is drawn in, which for a beamed note is the beam's
     */
    double stemCenterXSs(NoteElement note, Direction direction) {
        return StemGeometry.stemCenterXSs(note, require(note).getXSs(), direction);
    }

    /**
     * @param note      an element of the line these columns lay out, that satisfies
     *                  {@link songscribe.dom.ElementType#isNoteWithStem()}
     * @param direction the direction the stem is drawn in, which for a beamed note is the beam's
     * @return from the left to the right edge of the stem
     */
    Footprint stemFootprint(NoteElement note, Direction direction) {
        return StemGeometry.stemFootprint(note, require(note).getXSs(), direction);
    }

    /** @return the columns, in line order */
    public List<ElementColumn> columns() {
        return columns;
    }

    public int size() {
        return columns.size();
    }

    /**
     * The rightmost edge of any column, which need not be that of the last one. The line must hold a
     * column.
     */
    public double contentRightEdgeXSs() {
        return columnRightEdgesXSs().max().orElseThrow();
    }

    /**
     * @return the greater of {@code atLeastXSs} and the right edge of every column; a line with no
     *     column answers {@code atLeastXSs}
     */
    public double rightmostXSs(double atLeastXSs) {
        return columnRightEdgesXSs().reduce(atLeastXSs, Math::max);
    }

    private DoubleStream columnRightEdgesXSs() {
        return columns.stream().mapToDouble(ElementColumn::getRightEdgeXSs);
    }

    /**
     * @param span a span of the line these columns lay out
     */
    public SpanColumns spanColumns(Span<?> span) {
        return new SpanColumns(require(span.getAnchorElement()), require(span.getEndElement()));
    }

    /** The columns of the two ends of a span. */
    public record SpanColumns(ElementColumn anchorColumn, ElementColumn endColumn) {}
}
