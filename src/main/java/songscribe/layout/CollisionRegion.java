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
 * A sub-region of a composite element's bounding box used for collision detection, so that
 * higher stacking layers can nestle into the open space between sub-regions. Both offsets are
 * measured from the mark's top-left corner: {@code xOffsetSs} rightward from its left edge, and
 * {@code yOffsetSs} downward from its top edge.
 */
public record CollisionRegion(double xOffsetSs, double yOffsetSs, double widthSs, double heightSs) {

    public CollisionRegion translateYSs(double dySs) {
        return new CollisionRegion(xOffsetSs, yOffsetSs + dySs, widthSs, heightSs);
    }

    /**
     * @param markXSs the X of the mark's left edge on the line
     * @return this region's footprint, absolute on the line
     */
    public Footprint footprintAt(double markXSs) {
        return new Footprint(markXSs + xOffsetSs, widthSs);
    }

    public double bottomYSs() {
        return yOffsetSs + heightSs;
    }
}
