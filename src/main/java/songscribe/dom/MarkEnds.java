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

package songscribe.dom;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * The first and the last element of a mark that a reader found in a file. Both are in one line,
 * the end at or after the anchor. It names its elements as instances, so it is valid until an edit
 * or a load repair removes one of them from the line.
 */
public final class MarkEnds {

    private final Line line;

    private final StaffElement anchor;

    private final StaffElement end;

    private MarkEnds(Line line, StaffElement anchor, StaffElement end) {
        this.line = line;
        this.anchor = anchor;
        this.end = end;
    }

    /**
     * @param end not before {@code anchor} when the two are in one line
     * @return {@code null} when the two are in different lines
     */
    public static @Nullable MarkEnds of(ElementInLine anchor, ElementInLine end) {
        var line = anchor.line();

        return line == end.line() ? new MarkEnds(line, anchor.element(), end.element()) : null;
    }

    /**
     * Each index of {@code range} is the index of an element of {@code line}.
     */
    public static MarkEnds in(Line line, ElementRange range) {
        return new MarkEnds(line, line.getElement(range.begin()), line.getElement(range.end()));
    }

    public Line line() {
        return line;
    }

    StaffElement anchor() {
        return anchor;
    }

    ElementRange range() {
        return new ElementRange(line.getElementIndex(anchor), line.getElementIndex(end));
    }
}
