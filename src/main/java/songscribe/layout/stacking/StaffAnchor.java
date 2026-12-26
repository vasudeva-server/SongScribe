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
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * The anchored ceiling or floor an element stacks against: the side of the staff, the staff
 * position the anchor is taken from, and the margin the element keeps beyond it.
 */
record StaffAnchor(Direction direction, StaffPosition staffPosition, double marginSs) {

    private static final double NOTE_HEAD_RADIUS_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.NOTEHEAD_BLACK).heightSs() / 2.0;

    private static final StaffPosition TOP_STAFF_LINE_POSITION =
        new StaffPosition(-StaffPosition.OUTERMOST_STAFF_LINE_SP);

    static StaffAnchor aboveTopStaffLine(double marginSs) {
        return new StaffAnchor(Direction.UP, TOP_STAFF_LINE_POSITION, marginSs);
    }

    /**
     * @return the Y that the margin is measured from: the outer edge of a notehead at the staff
     *     position when that is on the outer staff line or beyond, and otherwise the outer staff line
     */
    double boundYSs() {
        if (direction.isAtOrBeyondStaffEdge(staffPosition)) {
            return staffPosition.toSs() + direction.ySign() * NOTE_HEAD_RADIUS_SS;
        }

        return direction.ySign() * Staff.STAFF_HALF_SS;
    }
}
