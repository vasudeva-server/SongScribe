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

/**
 * An element's horizontal footprint on the staff: where it starts and how wide it is.
 *
 * @param xSs the X of the left edge, absolute on the line
 */
public record Footprint(double xSs, double widthSs) {

    /**
     * @param rightXSs not left of {@code leftXSs}
     */
    public static Footprint spanning(double leftXSs, double rightXSs) {
        return new Footprint(leftXSs, rightXSs - leftXSs);
    }

    public double rightXSs() {
        return xSs + widthSs;
    }

    public Footprint shiftedBy(double offsetSs) {
        return new Footprint(xSs + offsetSs, widthSs);
    }

    public Footprint expandedBy(double marginSs) {
        return new Footprint(xSs - marginSs, widthSs + 2 * marginSs);
    }
}
