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

/**
 * An element together with the line that holds it. It is valid until an edit or a load repair
 * removes the element from the line.
 */
public final class ElementInLine implements ChangePlace {

    private final Line line;

    private final StaffElement element;

    private ElementInLine(Line line, StaffElement element) {
        this.line = line;
        this.element = element;
    }

    /**
     * The line has an element at {@code index}.
     */
    public static ElementInLine at(Line line, int index) {
        return new ElementInLine(line, line.getElement(index));
    }

    public Line line() {
        return line;
    }

    public StaffElement element() {
        return element;
    }
}
