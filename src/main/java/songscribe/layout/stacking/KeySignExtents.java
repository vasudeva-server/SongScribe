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

import songscribe.dom.Key;
import songscribe.layout.StaffExtents;

/**
 * The room that key signs reserve on a line, apart from that of everything else, so that a layer
 * that holds it can be read without it.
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
            StackingUtils.reserveInk(extents, accidental.inkBoundsSs().translateXSs(leftXSs));
        }
    }

    void addAll(KeySignExtents other) {
        extents.reserveAll(other.extents);
    }

    /** A sign reserved here later does not reach {@code layer}. */
    void addTo(StaffExtents layer) {
        layer.reserveAll(extents);
    }

    /** @return new extents; {@code layer} keeps its signs */
    StaffExtents layerWithoutSigns(StaffExtents layer) {
        return layer.without(extents);
    }
}
