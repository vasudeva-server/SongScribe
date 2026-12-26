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
import songscribe.dom.Key;
import songscribe.layout.Footprint;
import songscribe.layout.StaffExtents;
import songscribe.layout.SupportPadding;

/**
 * The room that the key signs of a line reserve. Marks clear it, and the height of the line and the
 * credits ignore it, so never reserve a key sign in a {@link StaffExtents} layer.
 */
class KeySignExtents {

    private final StaffExtents extents = new StaffExtents();

    /**
     * Each sign takes its own footprint, so that a high sign does not push up a mark over a low one.
     *
     * @param leftXSs where the left edge of {@code run} is drawn, absolute on the line
     */
    void reserveRun(Key.AccidentalRun run, double leftXSs) {
        for (var accidental : run.accidentals()) {
            extents.reserveInk(accidental.inkBoundsSs().translateXSs(leftXSs));
        }
    }

    double innerEdgeYSs(
        Direction direction, StaffExtents.PlacedProfile element, SupportPadding padding, double limitYSs) {

        return extents.innerEdgeYSs(direction, element, padding, limitYSs);
    }

    double outermostYSs(Direction direction, Footprint footprint, double limitYSs) {
        return extents.outermostYSs(direction, footprint, limitYSs);
    }
}
