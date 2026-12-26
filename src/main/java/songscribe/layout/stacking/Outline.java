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

package songscribe.layout.stacking;

import songscribe.layout.Footprint;
import songscribe.layout.StaffExtents;

/**
 * An element's footprint together with the shapes of its inner edge, which decides where it may
 * sit, and its outer edge, which it reserves for whatever stacks outside it. The two edges are
 * independent: the accent has a sloped inner edge and still reserves a flat outer one.
 *
 * @param inner measured from the footprint's left edge
 * @param outer measured from the footprint's left edge
 */
record Outline(
    Footprint footprint, StaffExtents.InnerProfile inner, StaffExtents.OuterProfile outer) {

    static Outline flat(Footprint footprint) {
        var widthSs = footprint.widthSs();

        return new Outline(footprint,
            StaffExtents.InnerProfile.flat(widthSs), StaffExtents.OuterProfile.flat(widthSs));
    }

    StaffExtents.PlacedProfile placedInner() {
        return new StaffExtents.PlacedProfile(footprint.xSs(), inner);
    }
}
