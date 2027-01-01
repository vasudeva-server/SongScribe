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

import songscribe.dom.Direction;
import songscribe.engraving.Staff;

/**
 * How high the content of a laid-out line reaches at each X, never lower than the top of the staff.
 * Immutable.
 */
public final class ContentSkyline {

    private static final double STAFF_TOP_YSS = -Staff.STAFF_HALF_SS;

    private final StaffExtents extents = new StaffExtents();

    /** @param content holds each mark where it is drawn, after the user's offset */
    public ContentSkyline(StaffExtents content) {
        extents.copyAboveFrom(content);
    }

    double heightAboveStaffSs() {
        return STAFF_TOP_YSS - extents.outermostYSs(Direction.UP, STAFF_TOP_YSS);
    }

    /** @return a Y from the middle staff line, so a smaller value is higher */
    double highestYSsOver(Footprint footprint) {
        return extents.outermostYSs(Direction.UP, footprint, STAFF_TOP_YSS);
    }
}
