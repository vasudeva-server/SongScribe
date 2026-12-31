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

package songscribe.ui.renderer;

import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutResult;

/**
 * Where the middle staff line of a drawn line lies. It converts between layout Y, which is
 * measured from that staff line, and component Y, which is measured from the top of the drawn line:
 * the top of its component on the screen.
 *
 * @param ySs the component Y of the middle staff line
 */
public record MiddleLine(double ySs) {

    public static MiddleLine of(LayoutResult layoutResult) {
        // The painted extent: the staff must sit where StaffSpacing reserved room for it,
        // and that reservation is floored. Using the measured content here would draw the staff
        // above the top of the line on any line whose ink stops at the staff, clipping it and
        // overlapping the line above.
        return new MiddleLine(layoutResult.paintAboveMidlineSs());
    }

    public double toComponentYSs(double layoutYSs) {
        return ySs + layoutYSs;
    }

    public double toComponentYSs(StaffPosition position) {
        return toComponentYSs(position.toSs());
    }

    public double toLayoutYSs(double componentYSs) {
        return componentYSs - ySs;
    }
}
