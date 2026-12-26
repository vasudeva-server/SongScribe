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

import songscribe.dom.Direction;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.layout.StaffExtents;
import songscribe.layout.SupportPadding;

/**
 * The inputs LilyPond's {@code Side_position_interface::aligned_side} places an element by.
 *
 * @param staffPaddingSs the minimum gap the element keeps from the staff line when the staff
 *                       clamp is the outward constraint
 */
record AlignedSide(
    Direction direction, double paddingSs, double staffPaddingSs, double horizonPaddingSs) {

    SupportPadding supportPadding() {
        return new SupportPadding(paddingSs, horizonPaddingSs);
    }

    /** @return the Y of the inner edge of an element that the staff alone holds out */
    double staffClampYSs() {
        // Padding is ink to ink, so it starts at the outer ink edge of the staff line.
        return direction.ySign()
            * (Staff.STAFF_HALF_SS + EngravingConstants.STAFF_LINE_HALF_THICKNESS_SS + staffPaddingSs);
    }
}
